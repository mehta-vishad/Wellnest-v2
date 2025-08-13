# WellNest Complete Demo Script
# This demonstrates the full workflow: Wellness → Productivity → Wellness

Write-Host "🎯 WellNest Distributed AI Assistant - Complete Demo" -ForegroundColor Cyan
Write-Host "====================================================" -ForegroundColor Cyan
Write-Host ""

# Step 1: Test Wellness Node Alone
Write-Host "📋 STEP 1: Testing Wellness Node (Standalone)" -ForegroundColor Yellow
Write-Host "Starting wellness node - will show fallback for productivity queries..." -ForegroundColor Gray
Write-Host ""

# This will demonstrate the fallback message when productivity node isn't available
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$PWD'; mvn exec:java -Dexec.mainClass='com.wellnest.WellNestApplication' -Dexec.args='wellness-node'; Read-Host 'Press Enter to close'"

Start-Sleep -Seconds 3

Write-Host "✅ Wellness node started!" -ForegroundColor Green
Write-Host "💡 Test queries in the wellness node window:" -ForegroundColor Cyan
Write-Host "   - Wellness query: 'I feel anxious'" -ForegroundColor White
Write-Host "   - Productivity query: 'help me study' (will show fallback message)" -ForegroundColor White
Write-Host ""

# Step 2: Test Both Nodes Together  
Write-Host "📋 STEP 2: Starting Both Nodes for Cross-Domain Routing" -ForegroundColor Yellow
Write-Host "This will demonstrate full cross-cluster communication..." -ForegroundColor Gray

Start-Sleep -Seconds 5

Write-Host "🚀 Starting both nodes now..." -ForegroundColor Magenta
& ".\start-node.bat" both

Write-Host ""
Write-Host "✅ Demo Complete!" -ForegroundColor Green
Write-Host ""
Write-Host "🔍 What to test:" -ForegroundColor Cyan
Write-Host "1. In wellness node: wellness queries work locally" -ForegroundColor White  
Write-Host "2. In wellness node: productivity queries route to productivity node" -ForegroundColor White
Write-Host "3. In productivity node: productivity queries work locally" -ForegroundColor White
Write-Host "4. In productivity node: wellness queries route to wellness node" -ForegroundColor White
Write-Host ""
Write-Host "📝 Example test sequence:" -ForegroundColor Cyan
Write-Host "   Wellness window → 'I feel stressed' (local)" -ForegroundColor White
Write-Host "   Wellness window → 'help me study' (routes to productivity)" -ForegroundColor White  
Write-Host "   Productivity window → 'create study plan' (local)" -ForegroundColor White
Write-Host "   Productivity window → 'I feel anxious' (routes to wellness)" -ForegroundColor White
Write-Host ""
Write-Host "🎉 This demonstrates the complete distributed AI assistant!" -ForegroundColor Green
