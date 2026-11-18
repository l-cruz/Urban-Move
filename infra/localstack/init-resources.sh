#!/bin/bash
# Se ejecuta automáticamente cuando LocalStack está listo (/etc/localstack/init/ready.d).
# Crea el Data Lake (S3), las colas de ingesta con DLQ y un tópico SNS de alertas.
set -euo pipefail
BUCKET="${DATALAKE_BUCKET:-urbanmove-datalake}"

echo "[init] Bucket S3 $BUCKET"
awslocal s3 mb "s3://$BUCKET" || true
for layer in raw trusted curated quarantine; do
  awslocal s3api put-object --bucket "$BUCKET" --key "$layer/" >/dev/null
done

echo "[init] Colas SQS (ingesta + DLQ)"
awslocal sqs create-queue --queue-name urbanmove-ingest-dlq >/dev/null
DLQ_ARN=$(awslocal sqs get-queue-attributes \
  --queue-url http://sqs.us-east-1.localhost.localstack.cloud:4566/000000000000/urbanmove-ingest-dlq \
  --attribute-names QueueArn --query 'Attributes.QueueArn' --output text)
awslocal sqs create-queue --queue-name urbanmove-ingest \
  --attributes "{\"VisibilityTimeout\":\"60\",\"RedrivePolicy\":\"{\\\"deadLetterTargetArn\\\":\\\"$DLQ_ARN\\\",\\\"maxReceiveCount\\\":\\\"3\\\"}\"}" >/dev/null

echo "[init] Tópico SNS de alertas operativas"
awslocal sns create-topic --name urbanmove-ops-alerts >/dev/null

echo "[init] Recursos creados:"
awslocal s3 ls
awslocal sqs list-queues
