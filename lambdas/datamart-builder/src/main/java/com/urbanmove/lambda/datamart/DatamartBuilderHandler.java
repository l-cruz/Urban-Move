package com.urbanmove.lambda.datamart;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.lambda.model.InvocationType;
import software.amazon.awssdk.services.lambda.model.InvokeRequest;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Object;

import java.net.URI;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Lambda: construcción de data marts.
 *
 * <p>Se ejecuta cada 5 minutos (EventBridge) o a mano con {"windowStart": "...", "windowEnd": "..."}.
 * Flujo: lee eventos de la capa trusted para una ventana de horas completas, los agrega, guarda el
 * resultado en curated/ y hace upsert en los data marts (demanda, flota, viajes, mantenimiento).
 * Es incremental (solo la ventana, por defecto las últimas 3 horas) e idempotente (los cubos horarios se
 * sobrescriben). Al final consulta la vista de demanda y, si hay zonas en déficit, invoca la Lambda de
 * recolocación.
 */
public class DatamartBuilderHandler implements RequestHandler<Map<String, Object>, String> {

    private static final Logger LOG = Logger.getLogger(DatamartBuilderHandler.class.getName());
    private static final ObjectMapper MAPPER = new ObjectMapper();

    static final List<String> EVENT_TYPES = List.of(
            "VehiclePurchased", "VehicleReserved", "ReservationCancelled", "ReservationExpired",
            "RideStarted", "RideFinished", "VehicleBatteryLow",
            "VehicleWithdrawnForMaintenance", "VehicleReturnedToService",
            "VehicleMaintenanceStatusChanged", "VehicleRetired", "RelocationOrderCompleted");

    private static final String BUCKET = env("DATALAKE_BUCKET", "urbanmove-datalake");
    private static final String JDBC_URL = env("DATAMART_JDBC_URL", "jdbc:postgresql://localhost:5432/datamarts");
    private static final String DB_USER = env("DATAMART_DB_USER", "urbanmove");
    private static final String DB_PASSWORD = env("DATAMART_DB_PASSWORD", "urbanmove");
    private static final String RELOCATION_FUNCTION = env("RELOCATION_FUNCTION_NAME", "");
    private static final int DEFAULT_WINDOW_HOURS = Integer.parseInt(env("WINDOW_HOURS", "3"));

    private final S3Client s3 = s3Client();

    @Override
    public String handleRequest(Map<String, Object> input, Context context) {
        Instant end = input != null && input.get("windowEnd") != null
                ? Instant.parse((String) input.get("windowEnd"))
                : Instant.now().truncatedTo(ChronoUnit.HOURS).plus(1, ChronoUnit.HOURS);
        Instant start = input != null && input.get("windowStart") != null
                ? Instant.parse((String) input.get("windowStart"))
                : end.minus(DEFAULT_WINDOW_HOURS, ChronoUnit.HOURS);
        LOG.info("Construyendo data marts para [" + start + ", " + end + ")");

        try {
            List<JsonNode> events = readTrustedEvents(start, end);
            Aggregator.Result result = Aggregator.aggregate(events);
            writeCurated(start, result);

            try (Connection connection = DriverManager.getConnection(JDBC_URL, DB_USER, DB_PASSWORD)) {
                DatamartWriter writer = new DatamartWriter(connection);
                writer.write(result);
                int orders = proposeRelocations(writer);
                return "OK events=" + events.size() + " demandRows=" + result.demand.size()
                        + " rideRows=" + result.rides.size() + " relocationsProposed=" + orders;
            }
        } catch (Exception e) {
            // Se relanza: EventBridge/Lambda reintentan y la ventana se recalcula entera (idempotente).
            LOG.severe("Fallo construyendo data marts: " + e.getMessage());
            throw new IllegalStateException(e);
        }
    }

    private List<JsonNode> readTrustedEvents(Instant start, Instant end) throws Exception {
        List<JsonNode> events = new ArrayList<>();
        for (Instant hour = start.truncatedTo(ChronoUnit.HOURS); hour.isBefore(end); hour = hour.plus(1, ChronoUnit.HOURS)) {
            ZonedDateTime t = hour.atZone(ZoneOffset.UTC);
            for (String type : EVENT_TYPES) {
                String prefix = String.format("trusted/event_type=%s/year=%04d/month=%02d/day=%02d/hour=%02d/",
                        type, t.getYear(), t.getMonthValue(), t.getDayOfMonth(), t.getHour());
                var pages = s3.listObjectsV2Paginator(ListObjectsV2Request.builder()
                        .bucket(BUCKET).prefix(prefix).build());
                for (var page : pages) {
                    for (S3Object object : page.contents()) {
                        byte[] bytes = s3.getObjectAsBytes(GetObjectRequest.builder()
                                .bucket(BUCKET).key(object.key()).build()).asByteArray();
                        events.add(MAPPER.readTree(bytes));
                    }
                }
            }
        }
        return events;
    }

    /** Capa curated: resumen de la ventana en JSON, útil para auditoría y reconstruir marts. */
    private void writeCurated(Instant start, Aggregator.Result result) throws Exception {
        ZonedDateTime t = start.atZone(ZoneOffset.UTC);
        String base = String.format("curated/domain=%%s/year=%04d/month=%02d/day=%02d/hour=%02d/summary.json",
                t.getYear(), t.getMonthValue(), t.getDayOfMonth(), t.getHour());
        put(String.format(base, "demand"), MAPPER.writeValueAsString(result.demand.entrySet().stream()
                .map(e -> Map.of("hour", e.getKey().hour().toString(), "zoneId", e.getKey().zoneId(),
                        "vehicleType", e.getKey().vehicleType(),
                        "reservationAttempts", e.getValue().reservationAttempts(),
                        "ridesStarted", e.getValue().ridesStarted())).toList()));
        put(String.format(base, "rides"), MAPPER.writeValueAsString(result.rides.entrySet().stream()
                .map(e -> Map.of("hour", e.getKey().hour().toString(), "origin", e.getKey().originZoneId(),
                        "destination", e.getKey().destinationZoneId(),
                        "rides", e.getValue().rides(),
                        "totalDurationSeconds", e.getValue().totalDurationSeconds())).toList()));
    }

    private int proposeRelocations(DatamartWriter writer) throws Exception {
        List<DatamartWriter.Deficit> deficits = writer.findDeficits();
        if (deficits.isEmpty() || RELOCATION_FUNCTION.isBlank()) {
            return 0;
        }
        String surplus = writer.findSurplusZone();
        if (surplus == null) {
            LOG.warning("Hay zonas en déficit pero ninguna con exceso; no se propone recolocación");
            return 0;
        }
        try (LambdaClient lambda = lambdaClient()) {
            for (DatamartWriter.Deficit d : deficits) {
                String payload = MAPPER.writeValueAsString(Map.of(
                        "zoneId", d.zoneId(), "availableCount", d.available(),
                        "demandAttempts", d.demandAttempts(), "surplusZoneId", surplus));
                lambda.invoke(InvokeRequest.builder().functionName(RELOCATION_FUNCTION)
                        .invocationType(InvocationType.EVENT).payload(SdkBytes.fromUtf8String(payload)).build());
            }
        }
        return deficits.size();
    }

    private void put(String key, String json) {
        s3.putObject(PutObjectRequest.builder().bucket(BUCKET).key(key).contentType("application/json").build(),
                RequestBody.fromString(json));
    }

    private static String env(String name, String defaultValue) {
        String v = System.getenv(name);
        return v == null || v.isBlank() ? defaultValue : v;
    }

    private static S3Client s3Client() {
        S3ClientBuilder b = S3Client.builder().region(Region.of(env("AWS_REGION", "us-east-1")))
                .credentialsProvider(DefaultCredentialsProvider.create());
        String endpoint = System.getenv("AWS_ENDPOINT_URL");
        if (endpoint != null && !endpoint.isBlank()) {
            b.endpointOverride(URI.create(endpoint)).forcePathStyle(true);
        }
        return b.build();
    }

    private static LambdaClient lambdaClient() {
        var b = LambdaClient.builder().region(Region.of(env("AWS_REGION", "us-east-1")))
                .credentialsProvider(DefaultCredentialsProvider.create());
        String endpoint = System.getenv("AWS_ENDPOINT_URL");
        if (endpoint != null && !endpoint.isBlank()) {
            b.endpointOverride(URI.create(endpoint));
        }
        return b.build();
    }
}
