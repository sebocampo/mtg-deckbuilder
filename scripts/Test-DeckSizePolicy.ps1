# Test-DeckSizePolicy.ps1 - max deck size enforcement (Sprint 3)
#
# Proves the DeckSizePolicy behaviour around the Commander cap of 100:
# - the commander slot is RESERVED: in a Commander deck the card list
#   can never exceed 99, because the slot will always hold the 100th
#   card - adds and quantity increases judge the resulting size with
#   the slot counted, whether or not a commander is set yet;
# - setting a commander is NEVER size-blocked: at 99 it completes the
#   deck at exactly 100;
# - rejections change nothing;
# - Standard has NO cap: 60 is a minimum in the real rules, so a Standard
#   deck may grow past it (the policy only caps exact-size formats).
#
# Card ids are hardcoded (no Scryfall calls from this script):
#   Pantlaza, Sun-Favored (LCC) / Sol Ring (TRC) / a Forest printing.
# Needs: backend running on http://localhost:8081.
# Run-AllTests.ps1 picks this file up automatically (Test-*.ps1).

$base = "http://localhost:8081/api"
# Windows PowerShell 5.1 can default below TLS 1.2; keep consistent with the other suites.
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$pass = 0; $fail = 0
function Check($name, $condition) {
    if ($condition) { $script:pass++; Write-Host "PASS  $name" -ForegroundColor Green }
    else { $script:fail++; Write-Host "FAIL  $name" -ForegroundColor Red }
}

# Calls the API and returns @{ Status; Body } - never throws on 4xx/5xx.
function Call($method, $url, $body) {
    try {
        $params = @{ Method = $method; Uri = $url; ContentType = "application/json" }
        if ($null -ne $body) { $params.Body = ($body | ConvertTo-Json) }
        $r = Invoke-WebRequest @params -UseBasicParsing
        $parsed = $null
        if ($r.Content) { $parsed = $r.Content | ConvertFrom-Json }
        return @{ Status = [int]$r.StatusCode; Body = $parsed }
    } catch {
        $status = [int]$_.Exception.Response.StatusCode
        $content = $_.ErrorDetails.Message
        if (-not $content -and $_.Exception.Response) {
            try {
                $stream = $_.Exception.Response.GetResponseStream()
                $reader = New-Object System.IO.StreamReader($stream)
                $content = $reader.ReadToEnd()
            } catch {}
        }
        $parsed = $null
        if ($content) { try { $parsed = $content | ConvertFrom-Json } catch {} }
        return @{ Status = $status; Body = $parsed }
    }
}

$pantlazaId = "150a35f8-bbdc-4f6e-98e3-3bd6a3b8154a"
$solRingId  = "fc817e07-c1f3-469f-9cf7-0945dea7400f"
$forestId   = "2e781bfd-f8cb-4d20-b977-4359f3a21311"

$nameA = "Deck Size Policy Test - Commander"
$nameB = "Deck Size Policy Test - Standard"

# Pre-clean: leftovers with these names would trip the duplicate guard.
$existing = Call GET "$base/decks"
foreach ($d in @($existing.Body)) {
    if ($d.name -eq $nameA -or $d.name -eq $nameB) { Call DELETE "$base/decks/$($d.id)" | Out-Null }
}

# --- Commander deck: the list caps at 99, the slot is reserved ---
$deckA = Call POST "$base/decks" @{ name = $nameA; format = "COMMANDER" }
$idA = $deckA.Body.id
Check "setup: Commander deck created" ($null -ne $idA)

$r = Call POST "$base/decks/$idA/cards" @{ scryfallId = $forestId; quantity = 99 }
Check "99 cards accepted (budget full: 99 + reserved slot)" ($r.Status -eq 200)

$r = Call POST "$base/decks/$idA/cards" @{ scryfallId = $forestId; quantity = 1 }
Check "add to an existing row past 99 -> 400" ($r.Status -eq 400)

$r = Call POST "$base/decks/$idA/cards" @{ scryfallId = $solRingId; quantity = 1 }
Check "add of a new card past 99 -> 400" ($r.Status -eq 400)

$r = Call PUT "$base/decks/$idA/commander" @{ commanderScryfallId = $pantlazaId }
Check "commander always allowed to set at 99" ($r.Status -eq 200)

$get = Call GET "$base/decks/$idA"
$sum = ($get.Body.cards | Measure-Object -Property quantity -Sum).Sum
Check "deck complete at exactly 100 (99 + commander)" ($sum -eq 99 -and $null -ne $get.Body.commanderScryfallId)

$r = Call PATCH "$base/decks/$idA/cards" @{ scryfallId = $forestId; quantity = 100 }
Check "quantity increase past the cap -> 400" ($r.Status -eq 400)

$r = Call PATCH "$base/decks/$idA/cards" @{ scryfallId = $forestId; quantity = 98 }
Check "quantity decrease allowed (99 -> 98)" ($r.Status -eq 200)

$r = Call POST "$base/decks/$idA/cards" @{ scryfallId = $forestId; quantity = 2 }
Check "add jumping over the cap (98 + 2) -> 400" ($r.Status -eq 400)

$get = Call GET "$base/decks/$idA"
$forestRow = @($get.Body.cards | Where-Object { $_.scryfallId -eq $forestId })[0]
Check "rejections changed nothing (Forest still 98, commander set)" ($forestRow.quantity -eq 98 -and $null -ne $get.Body.commanderScryfallId)

$r = Call PATCH "$base/decks/$idA/cards" @{ scryfallId = $forestId; quantity = 99 }
Check "refill to exactly 99 + commander = 100 allowed" ($r.Status -eq 200)


# --- Standard deck: no cap (60 is a minimum, not a maximum) ---
$deckB = Call POST "$base/decks" @{ name = $nameB; format = "STANDARD" }
$idB = $deckB.Body.id
Check "setup: Standard deck created" ($null -ne $idB)

$r = Call POST "$base/decks/$idB/cards" @{ scryfallId = $forestId; quantity = 61 }
Check "Standard deck may exceed 60 cards" ($r.Status -eq 200)

$r = Call PATCH "$base/decks/$idB/cards" @{ scryfallId = $forestId; quantity = 150 }
Check "Standard quantity increase past 60 allowed" ($r.Status -eq 200)

# Cleanup.
Call DELETE "$base/decks/$idA" | Out-Null
Call DELETE "$base/decks/$idB" | Out-Null
$gone = Call GET "$base/decks/$idA"
Check "cleanup: test decks deleted (404)" ($gone.Status -eq 404)

Write-Host "`n$pass passed, $fail failed"
