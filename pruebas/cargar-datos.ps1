$ErrorActionPreference = "Stop"

$base = "http://127.0.0.1:8080"
$raiz = "F:\Workspace\vehiculos\pruebas"
$fotos = @("$raiz\foto1.jpg", "$raiz\foto2.jpg")
$jar = Join-Path $env:TEMP "vehiculos-cookies.txt"
$cuerpoJson = Join-Path $env:TEMP "vehiculos-body.json"
if (Test-Path $jar) { Remove-Item $jar }

function Escribir-Json($objeto) {
    $texto = $objeto | ConvertTo-Json -Compress
    [System.IO.File]::WriteAllText($cuerpoJson, $texto, (New-Object System.Text.UTF8Encoding($false)))
}

# Ejecuta curl.exe, valida el codigo HTTP y devuelve el cuerpo ya convertido de JSON.
function Invocar([string[]]$argumentos, [int]$esperado) {
    $salida = @(& curl.exe -s -w "`n%{http_code}" @argumentos)
    $codigo = [int]$salida[-1]
    $cuerpo = ""
    if ($salida.Count -gt 1) { $cuerpo = ($salida[0..($salida.Count - 2)] -join "`n") }
    if ($codigo -ne $esperado) {
        throw "Esperaba HTTP $esperado y llego $codigo. Cuerpo: $cuerpo"
    }
    if ($cuerpo.Trim().Length -gt 0) { return ($cuerpo | ConvertFrom-Json) }
    return $null
}

function Pedir-Csrf {
    $r = Invocar @("-b", $jar, "-c", $jar, "$base/api/auth/csrf") 200
    return $r.token
}

# --- Credenciales (no se guardan en ningun lado) ---
$usuario = Read-Host "Usuario admin"
$segura = Read-Host "Contrasena admin" -AsSecureString
$ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($segura)
$clave = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr)
[Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr)

# --- Login con flujo CSRF ---
$token = Pedir-Csrf
Escribir-Json @{ username = $usuario; password = $clave }
$clave = $null
Invocar @("-b", $jar, "-c", $jar, "-X", "POST",
    "-H", "Content-Type: application/json", "-H", "X-XSRF-TOKEN: $token",
    "--data-binary", "@$cuerpoJson", "$base/api/auth/login") 200 | Out-Null
Remove-Item $cuerpoJson
Write-Output "Login OK"

# El token CSRF se renueva al iniciar sesion: pedirlo de nuevo
$token = Pedir-Csrf

$vehiculos = @(
    @{ name = "Volkswagen Gol Trend 1.6 Pack I"; year = 2018; mileage = 85000; fuelType = "NAFTA"; transmission = "MANUAL"; price = 9500000; currency = "ARS"; publicationUrl = "https://example.com/aviso/gol-trend"; fotos = 6; disponible = $true },
    @{ name = "Toyota Hilux 2.8 TDI SRX 4x4 Cabina Doble Automatica Full Equipo"; year = 2021; mileage = 62000; fuelType = "DIESEL"; transmission = "AUTOMATICA"; price = 38500; currency = "USD"; publicationUrl = "https://example.com/aviso/hilux"; fotos = 2; disponible = $true },
    @{ name = "Fiat Cronos Drive 1.3"; year = 2022; mileage = 30000; fuelType = "NAFTA"; transmission = "MANUAL"; price = 14200000; currency = "ARS"; publicationUrl = "https://example.com/aviso/cronos"; fotos = 1; disponible = $true },
    @{ name = "Renault Kangoo Express Confort"; year = 2015; mileage = 140000; fuelType = "DIESEL"; transmission = "MANUAL"; price = 7800000; currency = "ARS"; publicationUrl = "https://example.com/aviso/kangoo"; fotos = 0; disponible = $true },
    @{ name = "Ford Ranger XLT 3.2 TDi 4x4"; year = 2019; mileage = 90000; fuelType = "DIESEL"; transmission = "AUTOMATICA"; price = 31000; currency = "USD"; publicationUrl = "https://example.com/aviso/ranger"; fotos = 3; disponible = $false }
)

foreach ($v in $vehiculos) {
    $datos = @{
        name = $v.name; year = $v.year; mileage = $v.mileage; fuelType = $v.fuelType
        transmission = $v.transmission; price = $v.price; currency = $v.currency
        publicationUrl = $v.publicationUrl
    }
    Escribir-Json $datos
    $creado = Invocar @("-b", $jar, "-c", $jar, "-X", "POST",
        "-H", "Content-Type: application/json", "-H", "X-XSRF-TOKEN: $token",
        "--data-binary", "@$cuerpoJson", "$base/api/admin/vehicles") 201
    $id = $creado.id
    Write-Output "Vehiculo $id creado: $($v.name)"

    $primera = $null
    for ($i = 0; $i -lt $v.fotos; $i++) {
        $foto = $fotos[$i % $fotos.Count]
        $img = Invocar @("-b", $jar, "-c", $jar, "-X", "POST",
            "-H", "X-XSRF-TOKEN: $token",
            "-F", "file=@$foto;type=image/jpeg",
            "$base/api/admin/vehicles/$id/images") 201
        if ($null -eq $primera) { $primera = $img.id }
    }
    if ($v.fotos -gt 0) {
        Invocar @("-b", $jar, "-c", $jar, "-X", "PATCH",
            "-H", "X-XSRF-TOKEN: $token",
            "$base/api/admin/vehicles/$id/images/$primera/primary") 200 | Out-Null
        Write-Output "  $($v.fotos) foto(s) subidas"
    }

    if ($v.disponible) {
        Escribir-Json @{ available = $true }
        Invocar @("-b", $jar, "-c", $jar, "-X", "PATCH",
            "-H", "Content-Type: application/json", "-H", "X-XSRF-TOKEN: $token",
            "--data-binary", "@$cuerpoJson", "$base/api/admin/vehicles/$id/availability") 200 | Out-Null
        Write-Output "  marcado como disponible"
    }
}

if (Test-Path $cuerpoJson) { Remove-Item $cuerpoJson }
Remove-Item $jar
Write-Output "Listo."