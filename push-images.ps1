param(
    [string]$Registry = "sumitmote",
    [string]$Tag = "1.0.1"
)

$env:DOCKER_REGISTRY = $Registry
$env:IMAGE_TAG = $Tag

Write-Host "Building images for $Registry ..."
docker compose build eureka-server api-gateway auth-service product-service inventory-service order-service notification-service kafka-shop-ui
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "Logging in to Docker registry..."
docker login
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "Pushing images..."
docker compose push eureka-server api-gateway auth-service product-service inventory-service order-service notification-service kafka-shop-ui
exit $LASTEXITCODE