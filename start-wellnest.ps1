# WellNest Distributed AI Assistant Startup Script for PowerShell

param(
    [Parameter(Position=0)]
    [ValidateSet("wellness", "productivity", "both")]
    [string]$NodeType = "both"
)

Write-Host "WellNest Distributed AI Assistant" -ForegroundColor Cyan
Write-Host "=================================" -ForegroundColor Cyan
Write-Host ""

# Check if .env file exists
if (Test-Path ".env") {
    Write-Host "✅ Found .env file - API key will be loaded automatically" -ForegroundColor Green
} else {
    Write-Host "❌ Error: .env file not found" -ForegroundColor Red
    Write-Host "Please create a .env file with: OPENAI_API_KEY=your_api_key_here" -ForegroundColor Yellow
    exit 1
}

function Start-WellnessNode {
    Write-Host "🧘 Starting Wellness Node on port 25251..." -ForegroundColor Blue
    Start-Process powershell -ArgumentList "-NoExit", "-Command", "mvn exec:java -Dexec.mainClass='com.wellnest.WellNestApplication' -Dexec.args='wellness-node 25251'"
}

function Start-ProductivityNode {
    Write-Host "📈 Starting Productivity Node on port 25252..." -ForegroundColor Green
    Start-Process powershell -ArgumentList "-NoExit", "-Command", "mvn exec:java -Dexec.mainClass='com.wellnest.WellNestApplication' -Dexec.args='productivity-node 25252'"
}

switch ($NodeType) {
    "wellness" {
        Start-WellnessNode
    }
    "productivity" {
        Start-ProductivityNode
    }
    "both" {
        Write-Host "🚀 Starting both WellNest nodes..." -ForegroundColor Magenta
        Write-Host ""
        
        Start-WellnessNode
        Write-Host "⏱️  Waiting 5 seconds before starting productivity node..." -ForegroundColor Yellow
        Start-Sleep -Seconds 5
        
        Start-ProductivityNode
        
        Write-Host ""
        Write-Host "✅ Both nodes are starting in separate PowerShell windows!" -ForegroundColor Green
        Write-Host ""
        Write-Host "Usage Tips:" -ForegroundColor Cyan
        Write-Host "- Wellness queries: 'I feel anxious', 'Help me journal'" -ForegroundColor White
        Write-Host "- Productivity queries: 'Create study plan', 'Algorithm tips'" -ForegroundColor White
        Write-Host "- Type 'quit' in any window to stop that node" -ForegroundColor White
        Write-Host "- Both nodes can handle cross-domain routing" -ForegroundColor White
        Write-Host ""
        Write-Host "Logs are saved to wellnest.log file" -ForegroundColor Gray
    }
}

Write-Host ""
Write-Host "Script execution completed!" -ForegroundColor Green
