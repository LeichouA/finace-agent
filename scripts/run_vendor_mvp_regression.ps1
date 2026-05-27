param(
    [string]$BaseUrl = "http://localhost:8080",
    [string]$CasesFile = "docs/vendor-mvp/vendor_regression_cases.json",
    [string]$OutputFile = "docs/vendor-mvp/vendor_regression_report.json",
    [int]$TimeoutSec = 120,
    [switch]$ForceVendorAgent
)

$ErrorActionPreference = "Stop"

if (-not (Test-Path $CasesFile)) {
    throw "Cases file not found: $CasesFile"
}

$cases = Get-Content -Path $CasesFile -Raw | ConvertFrom-Json
if (-not $cases -or $cases.Count -eq 0) {
    throw "No cases found in $CasesFile"
}

$endpoint = "$BaseUrl/api/multi-agent/chat"
$results = @()
$passed = 0
$failed = 0

Write-Host "Running vendor MVP regression against: $endpoint"
Write-Host "Total cases: $($cases.Count)"

foreach ($case in $cases) {
    $conversationId = [guid]::NewGuid().ToString()

    $payload = @{
        conversationId = $conversationId
        message        = $case.message
    }

    if ($ForceVendorAgent -or $case.expected_agent -eq "vendor") {
        $payload.agentType = "vendor"
    }

    $startedAt = Get-Date
    $status = "PASS"
    $reason = ""
    $httpOk = $false
    $businessOk = $false
    $keywordsOk = $false
    $responseCode = $null
    $content = ""

    try {
        $resp = Invoke-RestMethod -Method Post -Uri $endpoint -ContentType "application/json" -Body ($payload | ConvertTo-Json -Depth 8) -TimeoutSec $TimeoutSec

        if ($null -ne $resp) {
            $httpOk = $true
            $responseCode = $resp.code
            if ($resp.code -eq 200 -and $null -ne $resp.data) {
                $businessOk = $true
                $content = [string]$resp.data.content
            }
        }

        if ($businessOk -and -not [string]::IsNullOrWhiteSpace($content)) {
            if ($null -ne $case.expected_keywords_any -and $case.expected_keywords_any.Count -gt 0) {
                foreach ($kw in $case.expected_keywords_any) {
                    if ($content -like "*$kw*") {
                        $keywordsOk = $true
                        break
                    }
                }
            }
            else {
                $keywordsOk = $true
            }
        }

        if (-not $httpOk) {
            $status = "FAIL"
            $reason = "HTTP call failed"
        }
        elseif (-not $businessOk) {
            $status = "FAIL"
            $reason = "Business code not 200 or missing data"
        }
        elseif (-not $keywordsOk) {
            $status = "FAIL"
            $reason = "None of expected keywords matched"
        }
    }
    catch {
        $status = "FAIL"
        $reason = "Exception: $($_.Exception.Message)"
    }

    $elapsedMs = [int]((Get-Date) - $startedAt).TotalMilliseconds

    if ($status -eq "PASS") {
        $passed++
        Write-Host "[PASS] $($case.id) $($case.message)"
    }
    else {
        $failed++
        Write-Host "[FAIL] $($case.id) $reason"
    }

    $results += [pscustomobject]@{
        id                    = $case.id
        message               = $case.message
        intent                = $case.intent
        expected_agent        = $case.expected_agent
        expected_keywords_any = $case.expected_keywords_any
        status                = $status
        reason                = $reason
        response_code         = $responseCode
        elapsed_ms            = $elapsedMs
        content_preview       = if ($content.Length -gt 200) { $content.Substring(0, 200) + "..." } else { $content }
    }
}

$summary = [pscustomobject]@{
    base_url       = $BaseUrl
    endpoint       = $endpoint
    total          = $cases.Count
    passed         = $passed
    failed         = $failed
    pass_rate      = if ($cases.Count -gt 0) { [math]::Round(($passed * 100.0 / $cases.Count), 2) } else { 0 }
    generated_at   = (Get-Date).ToString("yyyy-MM-dd HH:mm:ss")
    force_vendor   = [bool]$ForceVendorAgent
    items          = $results
}

$summary | ConvertTo-Json -Depth 10 | Set-Content -Path $OutputFile -Encoding UTF8

Write-Host ""
Write-Host "Regression complete."
Write-Host "Passed: $passed / $($cases.Count)"
Write-Host "Failed: $failed"
Write-Host "Report: $OutputFile"

if ($failed -gt 0) {
    exit 2
}
