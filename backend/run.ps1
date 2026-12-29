$ErrorActionPreference = 'Stop'

$mavenSettingsPath = Join-Path $PSScriptRoot '.m2\settings-run.xml'
$localRepository = [System.Security.SecurityElement]::Escape((Join-Path $PSScriptRoot '.m2\repository'))
$settings = @"
<settings xmlns="http://maven.apache.org/SETTINGS/1.2.0">
  <localRepository>$localRepository</localRepository>
</settings>
"@

Set-Content -LiteralPath $mavenSettingsPath -Value $settings -Encoding UTF8
Push-Location $PSScriptRoot
try {
    & mvn -s $mavenSettingsPath spring-boot:run
    exit $LASTEXITCODE
}
finally {
    Pop-Location
}
