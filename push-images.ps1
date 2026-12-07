param(
    [string]$Registry = "sumitmote",
    [string]$Tag = "1.0.1"
)

$env:DOCKER_REGISTRY = $Registry
$env:IMAGE_TAG = $Tag

Write-Host "================================" -ForegroundColor Cyan
Write-Host "Kafka Shop Docker Build & Push" -ForegroundColor Cyan
Write-Host "================================" -ForegroundColor Cyan
Write-Host "Registry: $Registry" -ForegroundColor Yellow
Write-Host "Tag: $Tag" -ForegroundColor Yellow
Write-Host ""

Write-Host "Building Docker images..." -ForegroundColor Green
docker compose build eureka-server api-gateway product-service inventory-service order-service notification-service kafka-shop-ui
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host ""
Write-Host "Pushing images to Docker Hub..." -ForegroundColor Green
docker compose push eureka-server api-gateway product-service inventory-service order-service notification-service kafka-shop-ui

if ($LASTEXITCODE -eq 0) {
    Write-Host "✅ All images pushed successfully to Docker Hub!" -ForegroundColor Green
    Write-Host "View at: https://hub.docker.com/u/$Registry" -ForegroundColor Cyan
} else {
    Write-Host "❌ Push failed with exit code: $LASTEXITCODE" -ForegroundColor Red
}
exit $LASTEXITCODE