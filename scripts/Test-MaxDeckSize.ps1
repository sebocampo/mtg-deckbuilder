# Test-MaxDeckSize.ps1 - max deck size proof (Sprint 2 close-out / Sprint 3 warm-up)
# Builds a REAL 100-card Commander deck through the API: the Veloci-Ramp-Tor
# precon (The Lost Caverns of Ixalan Commander, led by Pantlaza, Sun-Favored).
# Decklist source: The Mana Grove's precon page (data from MTGJSON, from
# Wizards of the Coast's official decklist announcement).
#
# What it proves:
# - The add-card path holds up at full Commander scale: 86 add calls, 99 cards.
# - The commander endpoint accepts the real commander of a real deck.
# - Basic lands merge by quantity and stay copy-limit exempt (Forest x8).
# - Final counts are exact: 86 rows, quantities sum to 99, +1 commander = 100.
#
# Deck SIZE is derived, never stored (decision 18). Since the Sprint 3
# max-size task, size IS enforced on add for exact-size formats: the
# 101st-card probe at the end is a real check expecting a 400, and the
# deck must still total exactly 100 afterwards. (Baseline before the task:
# the same probe returned 200 - run recorded Nov 28, 2026.)
#
# Needs: backend running on http://localhost:8081 AND internet access
# (card names are resolved to Scryfall ids via api.scryfall.com).
# Runtime: 2 bulk name lookups + 86 adds - expect a minute or two.
# Run-AllTests.ps1 picks this file up automatically (Test-*.ps1).

$base = "http://localhost:8081/api"
# Windows PowerShell 5.1 can default below TLS 1.2; Scryfall requires 1.2+.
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

# Card names are resolved to Scryfall printing ids IN BULK via the
# /cards/collection endpoint (up to 75 identifiers per call, so 88 names
# take 2 requests instead of 88 - per-name lookups trip Scryfall's rate
# limiter partway through the deck). Anything the collection misses falls
# back to a /named lookup that retries on 429.
$script:idByName = @{}
$script:scryfallHeaders = @{ "User-Agent" = "CartasTestScript/1.0"; "Accept" = "application/json" }

function Resolve-All($names) {
    for ($i = 0; $i -lt $names.Count; $i += 75) {
        $chunk = @($names[$i..([Math]::Min($i + 74, $names.Count - 1))])
        $body = @{ identifiers = @($chunk | ForEach-Object { @{ name = $_ } }) } | ConvertTo-Json -Depth 4
        try {
            $resp = Invoke-RestMethod -Method Post -Uri "https://api.scryfall.com/cards/collection" -UseBasicParsing -Headers $script:scryfallHeaders -ContentType "application/json" -Body $body
            foreach ($card in @($resp.data)) {
                $script:idByName[$card.name] = $card.id
                # Double-faced cards: also register the front-face name.
                $front = ($card.name -split " // ")[0]
                if (-not $script:idByName.ContainsKey($front)) { $script:idByName[$front] = $card.id }
            }
        } catch {
            Write-Host "  collection lookup failed: $($_.Exception.Message)" -ForegroundColor Yellow
        }
        Start-Sleep -Milliseconds 150
    }
}

function Resolve-Id($name) {
    if ($script:idByName.ContainsKey($name)) { return $script:idByName[$name] }
    $url = "https://api.scryfall.com/cards/named?exact=" + [uri]::EscapeDataString($name)
    for ($attempt = 1; $attempt -le 3; $attempt++) {
        try {
            $card = Invoke-RestMethod -Uri $url -UseBasicParsing -Headers $script:scryfallHeaders
            $script:idByName[$name] = $card.id
            return $card.id
        } catch {
            $status = 0
            if ($_.Exception.Response) { $status = [int]$_.Exception.Response.StatusCode }
            if ($status -eq 429 -and $attempt -lt 3) { Start-Sleep -Seconds 3; continue }
            Write-Host "  resolve failed for '$name': $($_.Exception.Message)" -ForegroundColor Yellow
            return $null
        }
    }
    return $null
}

$deckName = "Max Size Test - Veloci-Ramp-Tor"
$commanderName = "Pantlaza, Sun-Favored"

# The 99: "Name|Quantity" - 86 distinct entries, quantities sum to 99.
$the99 = @(
    # Creatures (40)
    "Apex Altisaur|1", "Atzocan Seer|1", "Bellowing Aegisaur|1",
    "Bronzebeak Foragers|1", "Curious Altisaur|1", "Deathgorge Scavenger|1",
    "Dinosaur Egg|1", "Drover of the Mighty|1", "Earthshaker Dreadmaw|1",
    "Etali, Primal Storm|1", "Itzquinth, Firstborn of Gishath|1",
    "Ixalli's Lorekeeper|1", "Kinjalli's Sunwing|1", "Majestic Heliopterus|1",
    "Marauding Raptor|1", "Otepec Huntmaster|1", "Quartzwood Crasher|1",
    "Raging Regisaur|1", "Raging Swordtooth|1", "Rampaging Brontodon|1",
    "Ranging Raptors|1", "Regal Behemoth|1", "Regisaur Alpha|1",
    "Ripjaw Raptor|1", "Runic Armasaur|1", "Scion of Calamity|1",
    "Shifting Ceratops|1", "Sunfrill Imitator|1", "Temple Altisaur|1",
    "Thrashing Brontodon|1", "Thundering Spineback|1", "Topiary Stomper|1",
    "Verdant Sun's Avatar|1", "Wakening Sun's Avatar|1",
    "Wayta, Trainer Prodigy|1", "Wayward Swordtooth|1", "Wrathful Raptors|1",
    "Xenagos, God of Revels|1", "Zacama, Primal Calamity|1",
    "Zetalpa, Primal Dawn|1",
    # Sorceries (9)
    "Chandra's Ignition|1", "Cultivate|1", "Farseek|1", "Fiery Confluence|1",
    "Migration Path|1", "Rampant Growth|1", "Rishkar's Expertise|1",
    "Savage Stomp|1", "Thunderherd Migration|1",
    # Instants (4)
    "Akroma's Will|1", "Generous Gift|1", "Path to Exile|1",
    "Return of the Wildspeaker|1",
    # Artifacts (4)
    "Arcane Signet|1", "Lifecrafter's Bestiary|1", "Progenitor's Icon|1",
    "Sol Ring|1",
    # Enchantments (3)
    "Descendants' Path|1", "From the Rubble|1", "Rhythm of the Wild|1",
    # Lands (39 cards in 26 entries - basics ride as quantities)
    "Arch of Orazca|1", "Canopy Vista|1", "Cinder Glade|1",
    "Clifftop Retreat|1", "Command Tower|1", "Evolving Wilds|1",
    "Exotic Orchard|1", "Forest|8", "Fortified Village|1",
    "Furycalm Snarl|1", "Game Trail|1", "Jungle Shrine|1",
    "Kessig Wolf Run|1", "Mosswort Bridge|1", "Mountain|4",
    "Myriad Landscape|1", "Path of Ancestry|1", "Plains|4",
    "Rogue's Passage|1", "Secluded Courtyard|1", "Temple of the False God|1",
    "Terramorphic Expanse|1", "Thriving Bluff|1", "Thriving Grove|1",
    "Thriving Heath|1", "Unclaimed Territory|1"
)

# Resolve every name up front: the commander, the 99, and the probe card.
$allNames = @($commanderName) + @($the99 | ForEach-Object { ($_ -split "\|")[0] }) + @("Colossal Dreadmaw")
Resolve-All $allNames

# Pre-clean: a leftover deck with this name would trip the duplicate guard.
$existing = Call GET "$base/decks"
foreach ($d in @($existing.Body)) {
    if ($d.name -eq $deckName) { Call DELETE "$base/decks/$($d.id)" | Out-Null }
}

# Setup: create the deck, then set the commander through its own endpoint.
$created = Call POST "$base/decks" @{ name = $deckName; format = "COMMANDER" }
$deckId = $created.Body.id
Check "setup deck created" ($null -ne $deckId)

$commanderId = Resolve-Id $commanderName
Check "commander name resolved on Scryfall" ($null -ne $commanderId)
$setCmd = Call PUT "$base/decks/$deckId/commander" @{ commanderScryfallId = $commanderId }
Check "commander set (200, id matches)" ($setCmd.Status -eq 200 -and $setCmd.Body.commanderScryfallId -eq $commanderId)

# Build the 99, one add call per entry. Collect failures instead of stopping -
# at this scale you want the full damage report, not the first hole.
$addFails = @()
foreach ($entry in $the99) {
    $parts = $entry -split "\|"
    $cardName = $parts[0]; $qty = [int]$parts[1]
    $scryfallId = Resolve-Id $cardName
    if ($null -eq $scryfallId) { $addFails += "$cardName (name not resolved)"; continue }
    $r = Call POST "$base/decks/$deckId/cards" @{ scryfallId = $scryfallId; quantity = $qty }
    if ($r.Status -ne 200) { $addFails += "$cardName (HTTP $($r.Status))" }
}
if ($addFails.Count -gt 0) { Write-Host ("  failed adds: " + ($addFails -join "; ")) -ForegroundColor Yellow }
Check "all 86 adds succeeded" ($addFails.Count -eq 0)

# The counts: rows, copies, and the full 100 with the commander.
$final = Call GET "$base/decks/$deckId"
$rows = @($final.Body.cards).Count
$copies = ($final.Body.cards | Measure-Object -Property quantity -Sum).Sum
Check "deck has 86 card rows" ($rows -eq 86)
Check "quantities sum to 99" ($copies -eq 99)
Check "total deck size is exactly 100 (99 + commander)" (($copies + 1) -eq 100 -and $null -ne $final.Body.commanderScryfallId)

# Basic lands: one row, full quantity, no copy-limit complaint in Commander.
$forest = @($final.Body.cards | Where-Object { $_.quantity -eq 8 })
Check "Forest merged into one row of 8 (basic-land exemption)" ($forest.Count -eq 1)

# The 101st card: size is enforced on add for exact-size formats, so this
# is a real check expecting 400 - and the deck must be untouched by it.
$extraId = Resolve-Id "Colossal Dreadmaw"
$probe = Call POST "$base/decks/$deckId/cards" @{ scryfallId = $extraId; quantity = 1 }
Check "101st card rejected (400, deck size cap)" ($probe.Status -eq 400)
$afterProbe = Call GET "$base/decks/$deckId"
$afterCopies = ($afterProbe.Body.cards | Measure-Object -Property quantity -Sum).Sum
Check "rejected 101st card changed nothing (still 100)" (($afterCopies + 1) -eq 100)

# Cleanup: the test deck deletes itself; a 404 afterwards proves it.
Call DELETE "$base/decks/$deckId" | Out-Null
$gone = Call GET "$base/decks/$deckId"
Check "cleanup: test deck deleted (404)" ($gone.Status -eq 404)

Write-Host "`n$pass passed, $fail failed"
