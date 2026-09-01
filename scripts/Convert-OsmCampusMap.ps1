[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [string]$InputPath,

    [Parameter(Mandatory = $true)]
    [string]$OutputPath
)

$ErrorActionPreference = 'Stop'

if (-not (Test-Path -LiteralPath $InputPath -PathType Leaf)) {
    throw "OSM input file does not exist: $InputPath"
}

$osm = [xml](Get-Content -LiteralPath $InputPath -Raw -Encoding UTF8)
$nodeById = @{}

foreach ($node in @($osm.osm.node)) {
    $nodeById[$node.id] = [ordered]@{
        id = [string]$node.id
        latitude = [double]$node.lat
        longitude = [double]$node.lon
    }
}

function Get-Tags($element) {
    $tags = @{}
    foreach ($tag in @($element.tag)) {
        if ($null -ne $tag.k) {
            $tags[[string]$tag.k] = [string]$tag.v
        }
    }
    return $tags
}

function Get-FeatureKind($tags) {
    if ($tags.ContainsKey('building')) { return 'building' }
    if ($tags.ContainsKey('highway')) {
        if ($tags.highway -in @('footway', 'path', 'pedestrian', 'steps', 'corridor', 'cycleway')) {
            return 'path'
        }
        return 'road'
    }
    if ($tags.ContainsKey('natural') -and $tags.natural -in @('water', 'wood', 'grassland')) {
        if ($tags.natural -eq 'water') { return 'water' }
        return 'green'
    }
    if ($tags.ContainsKey('water')) { return 'water' }
    if ($tags.ContainsKey('leisure')) {
        if ($tags.leisure -in @('pitch', 'stadium')) { return 'sport' }
        if ($tags.leisure -in @('park', 'garden')) { return 'green' }
    }
    if ($tags.ContainsKey('landuse') -and $tags.landuse -in @('grass', 'forest', 'recreation_ground')) {
        return 'green'
    }
    if ($tags.ContainsKey('amenity')) {
        if ($tags.amenity -eq 'parking') { return 'parking' }
        if ($tags.amenity -eq 'university') { return 'campus-boundary' }
        return 'poi-area'
    }
    return $null
}

$features = [System.Collections.Generic.List[object]]::new()
$campusBoundary = $null

foreach ($way in @($osm.osm.way)) {
    $tags = Get-Tags $way
    $kind = Get-FeatureKind $tags
    if ($null -eq $kind) { continue }

    $nodeIds = @($way.nd | ForEach-Object { [string]$_.ref })
    $points = @($nodeIds | ForEach-Object { $nodeById[$_] } | Where-Object { $null -ne $_ })
    if ($points.Count -lt 2) { continue }

    $feature = [ordered]@{
        id = "way-$($way.id)"
        kind = $kind
        subtype = if ($tags.ContainsKey('highway')) { $tags.highway } elseif ($tags.ContainsKey('building')) { $tags.building } elseif ($tags.ContainsKey('leisure')) { $tags.leisure } else { '' }
        name = if ($tags.ContainsKey('name')) { $tags.name } else { '' }
        nodeIds = $nodeIds
        points = $points | ForEach-Object {
            [ordered]@{ latitude = $_.latitude; longitude = $_.longitude }
        }
    }
    $features.Add($feature)
    if ($kind -eq 'campus-boundary' -and $null -eq $campusBoundary) {
        $campusBoundary = $feature.points
    }
}

foreach ($node in @($osm.osm.node)) {
    $tags = Get-Tags $node
    if (-not $tags.ContainsKey('name')) { continue }
    $features.Add([ordered]@{
        id = "node-$($node.id)"
        kind = 'poi'
        subtype = if ($tags.ContainsKey('amenity')) { $tags.amenity } elseif ($tags.ContainsKey('highway')) { $tags.highway } else { '' }
        name = $tags.name
        nodeIds = @([string]$node.id)
        points = @([ordered]@{ latitude = [double]$node.lat; longitude = [double]$node.lon })
    })
}

$bounds = [ordered]@{
    minLatitude = [double]$osm.osm.bounds.minlat
    minLongitude = [double]$osm.osm.bounds.minlon
    maxLatitude = [double]$osm.osm.bounds.maxlat
    maxLongitude = [double]$osm.osm.bounds.maxlon
}

$document = [ordered]@{
    formatVersion = 1
    source = 'OpenStreetMap export'
    attribution = ('{0} OpenStreetMap contributors {1} ODbL 1.0' -f [char]0x00A9, [char]0x00B7)
    bounds = $bounds
    campusBoundary = $campusBoundary
    features = $features
}

$parent = Split-Path -Parent $OutputPath
New-Item -ItemType Directory -Path $parent -Force | Out-Null
$document | ConvertTo-Json -Depth 20 -Compress | Set-Content -LiteralPath $OutputPath -Encoding UTF8
Write-Output "Wrote $($features.Count) features to $OutputPath"
