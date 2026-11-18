# Despliega las 5 Lambdas en LocalStack desde PowerShell (Windows), sin bash ni AWS CLI en el equipo.
# Equivalente a infra/scripts/deploy-lambdas.sh: compila con Maven, copia los JAR al contenedor de LocalStack
# y usa awslocal (incluido en la imagen de LocalStack) para crear las funciones y sus disparadores:
#   urbanmove-ingest (SQS)  -> analytic-ingestion
#   EventBridge cada 5 min  -> reservation-expiry, datamart-builder
# Uso (desde la raiz del repo, con docker compose levantado):
#   powershell -ExecutionPolicy Bypass -File infra\scripts\deploy-lambdas.ps1
$ErrorActionPreference = "Continue"

$Container  = "urbanmove-localstack"
$Token      = if ($env:INTERNAL_TOKEN) { $env:INTERNAL_TOKEN } else { "dev-internal-token" }
$DbUser     = if ($env:POSTGRES_USER) { $env:POSTGRES_USER } else { "urbanmove" }
$DbPassword = if ($env:POSTGRES_PASSWORD) { $env:POSTGRES_PASSWORD } else { "urbanmove" }
$Lake       = "http://localstack:4566"   # visto desde los contenedores de las Lambdas

function Fail($msg) { Write-Host "ERROR: $msg" -ForegroundColor Red; exit 1 }

function AwsLocal {
    $out = docker exec $Container awslocal @args 2>&1
    if ($LASTEXITCODE -ne 0) { Fail "awslocal $($args -join ' ') -> $out" }
    return $out
}

docker inspect -f "{{.State.Running}}" $Container 2>$null | Out-Null
if ($LASTEXITCODE -ne 0) { Fail "El contenedor $Container no existe. Ejecuta antes: docker compose up -d --build" }

Write-Host "[1/3] Compilando Lambdas (mvn -f lambdas/pom.xml package)"
mvn -q -f lambdas/pom.xml package -DskipTests
if ($LASTEXITCODE -ne 0) { Fail "Maven no pudo compilar las Lambdas" }

docker exec $Container mkdir -p /tmp/lambdas | Out-Null

function Deploy($name, $handler, $envVars) {
    Write-Host "[2/3] Desplegando $name"
    $jar = "lambdas/$name/target/$name.jar"
    if (-not (Test-Path $jar)) { Fail "No existe $jar" }
    docker cp $jar "${Container}:/tmp/lambdas/$name.jar" | Out-Null
    if ($LASTEXITCODE -ne 0) { Fail "No se pudo copiar $jar al contenedor" }

    docker exec $Container awslocal lambda get-function --function-name $name 2>&1 | Out-Null
    if ($LASTEXITCODE -eq 0) {
        AwsLocal lambda update-function-code --function-name $name --zip-file "fileb:///tmp/lambdas/$name.jar" | Out-Null
        # LocalStack no admite cambiar la configuracion mientras se actualiza el codigo
        docker exec $Container awslocal lambda wait function-updated --function-name $name 2>&1 | Out-Null
        AwsLocal lambda update-function-configuration --function-name $name --environment $envVars | Out-Null
    } else {
        AwsLocal lambda create-function --function-name $name --runtime java21 --handler $handler `
            --role arn:aws:iam::000000000000:role/lambda-role --timeout 60 --memory-size 512 `
            --zip-file "fileb:///tmp/lambdas/$name.jar" --environment $envVars | Out-Null
    }
}

Deploy "reservation-expiry" "com.urbanmove.lambda.expiry.ReservationExpiryHandler" `
    "Variables={RESERVATIONS_SERVICE_URL=http://reservations:8080,INTERNAL_TOKEN=$Token}"
Deploy "maintenance-detection" "com.urbanmove.lambda.maintenance.MaintenanceDetectionHandler" `
    "Variables={MAINTENANCE_SERVICE_URL=http://maintenance:8080,INTERNAL_TOKEN=$Token}"
Deploy "relocation-proposer" "com.urbanmove.lambda.relocation.RelocationProposerHandler" `
    "Variables={RELOCATION_SERVICE_URL=http://relocation:8080,INTERNAL_TOKEN=$Token}"
Deploy "analytic-ingestion" "com.urbanmove.lambda.ingestion.AnalyticIngestionHandler" `
    "Variables={DATALAKE_BUCKET=urbanmove-datalake,AWS_ENDPOINT_URL=$Lake}"
Deploy "datamart-builder" "com.urbanmove.lambda.datamart.DatamartBuilderHandler" `
    "Variables={DATALAKE_BUCKET=urbanmove-datalake,AWS_ENDPOINT_URL=$Lake,DATAMART_JDBC_URL=jdbc:postgresql://postgres:5432/datamarts,DATAMART_DB_USER=$DbUser,DATAMART_DB_PASSWORD=$DbPassword,RELOCATION_FUNCTION_NAME=relocation-proposer}"

Write-Host "[3/3] Conectando disparadores"
$queueUrl = (AwsLocal sqs get-queue-url --queue-name urbanmove-ingest --query QueueUrl --output text).Trim()
$queueArn = (AwsLocal sqs get-queue-attributes --queue-url $queueUrl --attribute-names QueueArn `
    --query Attributes.QueueArn --output text).Trim()
$mappings = (AwsLocal lambda list-event-source-mappings --function-name analytic-ingestion `
    --query "length(EventSourceMappings)" --output text).Trim()
if ($mappings -eq "0") {
    AwsLocal lambda create-event-source-mapping --function-name analytic-ingestion --event-source-arn $queueArn `
        --batch-size 10 --function-response-types ReportBatchItemFailures | Out-Null
} else {
    Write-Host "  (mapping SQS ya existia)"
}

function Schedule($rule, $function) {
    AwsLocal events put-rule --name $rule --schedule-expression "rate(5 minutes)" | Out-Null
    $arn = (AwsLocal lambda get-function --function-name $function --query Configuration.FunctionArn --output text).Trim()
    AwsLocal events put-targets --rule $rule --targets "Id=1,Arn=$arn" | Out-Null
}
Schedule "expire-reservations-every-5m" "reservation-expiry"
Schedule "build-datamarts-every-5m" "datamart-builder"

Write-Host ""
Write-Host "Listo. Funciones desplegadas:" -ForegroundColor Green
docker exec $Container awslocal lambda list-functions --query "Functions[].FunctionName" --output text
Write-Host "Probar a mano:  docker exec $Container awslocal lambda invoke --function-name datamart-builder /tmp/out.json"
