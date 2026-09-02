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

function Get-WayPoints($way) {
    $nodeIds = @($way.nd | ForEach-Object { [string]$_.ref })
    $points = @($way.nd | ForEach-Object {
        $node = $nodeById[[string]$_.ref]
        if ($null -ne $node) { return $node }
        if ($null -ne $_.lat -and $null -ne $_.lon) {
            return [ordered]@{
                id = [string]$_.ref
                latitude = [double]$_.lat
                longitude = [double]$_.lon
            }
        }
    } | Where-Object { $null -ne $_ })
    return [pscustomobject]@{
        NodeIds = $nodeIds
        Points = $points
    }
}

$campusWay = @($osm.osm.way | Where-Object {
    $tags = Get-Tags $_
    $tags.amenity -eq 'university' -and $tags.wikidata -eq 'Q7269117'
}) | Select-Object -First 1

if ($null -eq $campusWay) {
    throw 'Could not find the QNU university boundary in the OSM input.'
}

$campusWayPoints = Get-WayPoints $campusWay
if ($campusWayPoints.Points.Count -lt 3) {
    throw 'The QNU boundary does not contain enough points.'
}

# The downloaded OSM response covers a larger urban area. Keep a small margin around
# the university outline so the interactive map starts focused on the campus itself.
$latitudeMargin = 0.00055
$longitudeMargin = 0.00065
$boundaryLatitudes = @($campusWayPoints.Points | ForEach-Object { [double]$_.latitude })
$boundaryLongitudes = @($campusWayPoints.Points | ForEach-Object { [double]$_.longitude })
$bounds = [ordered]@{
    minLatitude = [double](($boundaryLatitudes | Measure-Object -Minimum).Minimum - $latitudeMargin)
    minLongitude = [double](($boundaryLongitudes | Measure-Object -Minimum).Minimum - $longitudeMargin)
    maxLatitude = [double](($boundaryLatitudes | Measure-Object -Maximum).Maximum + $latitudeMargin)
    maxLongitude = [double](($boundaryLongitudes | Measure-Object -Maximum).Maximum + $longitudeMargin)
}

function Test-FeatureIntersectsBounds($points) {
    if ($points.Count -eq 0) { return $false }

    $latitudes = @($points | ForEach-Object { [double]$_.latitude })
    $longitudes = @($points | ForEach-Object { [double]$_.longitude })
    $minimumLatitude = ($latitudes | Measure-Object -Minimum).Minimum
    $maximumLatitude = ($latitudes | Measure-Object -Maximum).Maximum
    $minimumLongitude = ($longitudes | Measure-Object -Minimum).Minimum
    $maximumLongitude = ($longitudes | Measure-Object -Maximum).Maximum

    return -not (
        $maximumLatitude -lt $bounds.minLatitude -or
        $minimumLatitude -gt $bounds.maxLatitude -or
        $maximumLongitude -lt $bounds.minLongitude -or
        $minimumLongitude -gt $bounds.maxLongitude
    )
}

$features = [System.Collections.Generic.List[object]]::new()
$campusBoundary = @($campusWayPoints.Points | ForEach-Object {
    [ordered]@{ latitude = $_.latitude; longitude = $_.longitude }
})

foreach ($way in @($osm.osm.way)) {
    $tags = Get-Tags $way
    $kind = Get-FeatureKind $tags
    if ($null -eq $kind) { continue }

    $wayPoints = Get-WayPoints $way
    $nodeIds = $wayPoints.NodeIds
    $points = $wayPoints.Points
    if ($points.Count -lt 2) { continue }
    if ($kind -eq 'campus-boundary') { continue }
    if (-not (Test-FeatureIntersectsBounds $points)) { continue }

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
}

foreach ($node in @($osm.osm.node)) {
    $tags = Get-Tags $node
    if (-not $tags.ContainsKey('name')) { continue }
    $point = [ordered]@{ latitude = [double]$node.lat; longitude = [double]$node.lon }
    if (-not (Test-FeatureIntersectsBounds @($point))) { continue }
    $features.Add([ordered]@{
        id = "node-$($node.id)"
        kind = 'poi'
        subtype = if ($tags.ContainsKey('amenity')) { $tags.amenity } elseif ($tags.ContainsKey('highway')) { $tags.highway } else { '' }
        name = $tags.name
        nodeIds = @([string]$node.id)
        points = @($point)
    })
}

$document = [ordered]@{
    formatVersion = 1
    source = 'OpenStreetMap export cropped to the QNU campus boundary'
    attribution = ('{0} OpenStreetMap contributors {1} ODbL 1.0' -f [char]0x00A9, [char]0x00B7)
    bounds = $bounds
    campusBoundary = $campusBoundary
    features = $features
}

$parent = Split-Path -Parent $OutputPath
New-Item -ItemType Directory -Path $parent -Force | Out-Null
[System.IO.File]::WriteAllText(
    $OutputPath,
    ($document | ConvertTo-Json -Depth 20 -Compress),
    [System.Text.UTF8Encoding]::new($false)
)
Write-Output "Wrote $($features.Count) features to $OutputPath"
