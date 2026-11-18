#!/bin/bash
# Empaqueta y despliega las 5 Lambdas en LocalStack, y las conecta a eventos reales:
#   urbanmove-ingest (SQS)  -> analytic-ingestion
#   EventBridge cada 5 min  -> reservation-expiry, datamart-builder
# Uso (desde la raíz, con docker compose levantado):  bash infra/scripts/deploy-lambdas.sh
# Requiere: mvn + aws CLI en el host. Para evitar instalar la CLI: docker exec urbanmove-localstack awslocal ...
set -euo pipefail

ENDPOINT="${AWS_ENDPOINT_URL:-http://localhost:4566}"
export AWS_ACCESS_KEY_ID="${AWS_ACCESS_KEY_ID:-test}" AWS_SECRET_ACCESS_KEY="${AWS_SECRET_ACCESS_KEY:-test}"
export AWS_DEFAULT_REGION="${AWS_DEFAULT_REGION:-us-east-1}"
aws_() { aws --endpoint-url "$ENDPOINT" "$@"; }

# URLs vistas desde dentro de los contenedores Lambda (misma red de docker compose)
INTERNAL_TOKEN="${INTERNAL_TOKEN:-dev-internal-token}"
LAKE_ENDPOINT="http://localstack:4566"

echo "[1/3] Compilando Lambdas (mvn -f lambdas/pom.xml package)"
mvn -q -f lambdas/pom.xml package -DskipTests

deploy() { # nombre, handler, env-json
  local name=$1 handler=$2 env=$3
  local jar="lambdas/$name/target/$name.jar"
  echo "[2/3] Desplegando $name"
  if aws_ lambda get-function --function-name "$name" >/dev/null 2>&1; then
    aws_ lambda update-function-code --function-name "$name" --zip-file "fileb://$jar" >/dev/null
    aws_ lambda update-function-configuration --function-name "$name" --environment "$env" >/dev/null
  else
    aws_ lambda create-function --function-name "$name" --runtime java21 --handler "$handler" \
      --role arn:aws:iam::000000000000:role/lambda-role --timeout 60 --memory-size 512 \
      --zip-file "fileb://$jar" --environment "$env" >/dev/null
  fi
}

deploy reservation-expiry com.urbanmove.lambda.expiry.ReservationExpiryHandler \
  "Variables={RESERVATIONS_SERVICE_URL=http://reservations:8080,INTERNAL_TOKEN=$INTERNAL_TOKEN}"
deploy maintenance-detection com.urbanmove.lambda.maintenance.MaintenanceDetectionHandler \
  "Variables={MAINTENANCE_SERVICE_URL=http://maintenance:8080,INTERNAL_TOKEN=$INTERNAL_TOKEN}"
deploy relocation-proposer com.urbanmove.lambda.relocation.RelocationProposerHandler \
  "Variables={RELOCATION_SERVICE_URL=http://relocation:8080,INTERNAL_TOKEN=$INTERNAL_TOKEN}"
deploy analytic-ingestion com.urbanmove.lambda.ingestion.AnalyticIngestionHandler \
  "Variables={DATALAKE_BUCKET=urbanmove-datalake,AWS_ENDPOINT_URL=$LAKE_ENDPOINT}"
deploy datamart-builder com.urbanmove.lambda.datamart.DatamartBuilderHandler \
  "Variables={DATALAKE_BUCKET=urbanmove-datalake,AWS_ENDPOINT_URL=$LAKE_ENDPOINT,DATAMART_JDBC_URL=jdbc:postgresql://postgres:5432/datamarts,DATAMART_DB_USER=${POSTGRES_USER:-urbanmove},DATAMART_DB_PASSWORD=${POSTGRES_PASSWORD:-urbanmove},RELOCATION_FUNCTION_NAME=relocation-proposer}"

echo "[3/3] Conectando disparadores"
QUEUE_ARN=$(aws_ sqs get-queue-attributes \
  --queue-url "$ENDPOINT/000000000000/urbanmove-ingest" --attribute-names QueueArn \
  --query 'Attributes.QueueArn' --output text)
aws_ lambda create-event-source-mapping --function-name analytic-ingestion --event-source-arn "$QUEUE_ARN" \
  --batch-size 10 --function-response-types ReportBatchItemFailures >/dev/null 2>&1 || echo "  (mapping SQS ya existía)"

schedule() { # regla, función
  aws_ events put-rule --name "$1" --schedule-expression "rate(5 minutes)" >/dev/null
  local arn
  arn=$(aws_ lambda get-function --function-name "$2" --query 'Configuration.FunctionArn' --output text)
  aws_ events put-targets --rule "$1" --targets "Id=1,Arn=$arn" >/dev/null
}
schedule expire-reservations-every-5m reservation-expiry
schedule build-datamarts-every-5m datamart-builder
echo "Listo. Probar a mano:  aws --endpoint-url $ENDPOINT lambda invoke --function-name datamart-builder /dev/stdout"
