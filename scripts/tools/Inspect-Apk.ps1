param([Parameter(Mandatory=$true)][string]$ApkPath)
# Read-only APK inspection: APK Signing Block (v2/v3/v3.1) certificate extraction
# and binary AndroidManifest.xml decoding. Nothing from the APK is executed.
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
Add-Type -AssemblyName System.Security

function Read-U32([byte[]]$b, [int]$o) { return [BitConverter]::ToUInt32($b, $o) }
function Read-U16([byte[]]$b, [int]$o) { return [BitConverter]::ToUInt16($b, $o) }

# ---------- APK Signing Block ----------
$fs = [IO.File]::OpenRead($ApkPath)
try {
  $len = $fs.Length
  $tailLen = [Math]::Min(70000, $len)
  $tail = New-Object byte[] $tailLen
  $fs.Seek($len - $tailLen, 'Begin') | Out-Null
  [void]$fs.Read($tail, 0, $tailLen)
  $eocd = -1
  for ($i = $tailLen - 22; $i -ge 0; $i--) {
    if ($tail[$i] -eq 0x50 -and $tail[$i+1] -eq 0x4b -and $tail[$i+2] -eq 0x05 -and $tail[$i+3] -eq 0x06) { $eocd = $i; break }
  }
  if ($eocd -lt 0) { throw 'EOCD not found' }
  $cdOffset = [BitConverter]::ToUInt32($tail, $eocd + 16)
  $hdr = New-Object byte[] 24
  $fs.Seek([int64]$cdOffset - 24, 'Begin') | Out-Null
  [void]$fs.Read($hdr, 0, 24)
  $magic = [Text.Encoding]::ASCII.GetString($hdr, 8, 16)
  "SigningBlockMagicFound: $($magic -eq 'APK Sig Block 42')"
  if ($magic -eq 'APK Sig Block 42') {
    $blockSize = [BitConverter]::ToUInt64($hdr, 0)
    $start = [int64]$cdOffset - [int64]$blockSize - 8
    $blk = New-Object byte[] ([int]$blockSize + 8)
    $fs.Seek($start, 'Begin') | Out-Null
    [void]$fs.Read($blk, 0, $blk.Length)
    $pos = 8
    $endPairs = $blk.Length - 24
    $ids = @{ '7109871a' = 'v2'; 'f05368c0' = 'v3'; '1b93ad61' = 'v3.1'; '42726577' = 'padding'; '6dff800d' = 'source-stamp'; '504b4453' = 'dependency-info(AGP)'; '2146444e' = 'play-metadata' }
    while ($pos -lt $endPairs) {
      $pairLen = [BitConverter]::ToUInt64($blk, $pos)
      $id = [BitConverter]::ToUInt32($blk, $pos + 8)
      $hex = ('{0:x8}' -f $id)
      $name = $ids[$hex]; if (-not $name) { $name = "0x$hex" }
      "SigningBlockEntry: $name (len $pairLen)"
      if ($name -in 'v2','v3','v3.1') {
        $v = $pos + 12
        $signersLen = Read-U32 $blk $v; $v += 4
        $signerEnd = $v + $signersLen
        $n = 0
        while ($v -lt $signerEnd) {
          $signerLen = Read-U32 $blk $v; $v += 4
          $s = $v
          $signedDataLen = Read-U32 $blk $s; $sd = $s + 4
          $digestsLen = Read-U32 $blk $sd; $c = $sd + 4 + $digestsLen
          $certsLen = Read-U32 $blk $c; $cp = $c + 4; $certsEnd = $cp + $certsLen
          while ($cp -lt $certsEnd) {
            $certLen = Read-U32 $blk $cp; $cp += 4
            $der = New-Object byte[] $certLen
            [Array]::Copy($blk, $cp, $der, 0, $certLen)
            $cp += $certLen
            $x = New-Object System.Security.Cryptography.X509Certificates.X509Certificate2 (,$der)
            $sha = [System.Security.Cryptography.SHA256]::Create()
            $fp = ($sha.ComputeHash($der) | ForEach-Object { $_.ToString('x2') }) -join ''
            "  [$name signer $n] Subject: $($x.Subject)"
            "  [$name signer $n] Issuer: $($x.Issuer)"
            "  [$name signer $n] Serial: $($x.SerialNumber)"
            "  [$name signer $n] Valid: $($x.NotBefore.ToString('yyyy-MM-dd')) .. $($x.NotAfter.ToString('yyyy-MM-dd'))"
            "  [$name signer $n] SigAlg: $($x.SignatureAlgorithm.FriendlyName)  KeyAlg: $($x.PublicKey.Oid.FriendlyName)"
            "  [$name signer $n] CertSHA256: $fp"
          }
          if ($name -ne 'v2') {
            $after = $c + 4 + $certsLen
            $minSdk = Read-U32 $blk $after; $maxSdk = Read-U32 $blk ($after + 4)
            "  [$name signer $n] minSdk=$minSdk maxSdk=$maxSdk"
          }
          $v = $s + $signerLen
          $n++
        }
      }
      $pos += 8 + [int64]$pairLen
    }
  }
} finally { $fs.Dispose() }

# ---------- Binary AndroidManifest.xml ----------
$z = [IO.Compression.ZipFile]::OpenRead($ApkPath)
try {
  $e = $z.GetEntry('AndroidManifest.xml')
  $ms = New-Object IO.MemoryStream
  $st = $e.Open(); $st.CopyTo($ms); $st.Dispose()
  $b = $ms.ToArray()
} finally { $z.Dispose() }

$strings = @(); $resMap = @()
$attrNames = @{ 0x01010003='name'; 0x0101020c='minSdkVersion'; 0x01010270='targetSdkVersion'; 0x01010271='maxSdkVersion'; 0x0101021b='versionCode'; 0x0101021c='versionName'; 0x01010010='exported'; 0x01010006='permission'; 0x0101000e='enabled'; 0x01010599='foregroundServiceType'; 0x01010024='value'; 0x01010025='resource'; 0x01010000='theme'; 0x01010001='label'; 0x01010002='icon'; 0x0101057a='compileSdkVersion'; 0x0101057b='compileSdkVersionCodename'; 0x0101001d='launchMode'; 0x01010028='required'; 0x010103b7='protectionLevel' }
function Get-Str([int]$i) { if ($i -ge 0 -and $i -lt $script:strings.Count) { return $script:strings[$i] } return $null }
$p = 8
$depth = 0
$out = New-Object System.Collections.Generic.List[string]
while ($p -lt $b.Length) {
  $type = Read-U16 $b $p; $hsz = Read-U16 $b ($p + 2); $csz = Read-U32 $b ($p + 4)
  if ($csz -eq 0) { break }
  if ($type -eq 0x0001) {
    $count = Read-U32 $b ($p + 8); $flags = Read-U32 $b ($p + 16); $sStart = Read-U32 $b ($p + 20)
    $utf8 = ($flags -band 0x100) -ne 0
    $list = New-Object string[] $count
    for ($i = 0; $i -lt $count; $i++) {
      $off = $p + $sStart + (Read-U32 $b ($p + $hsz + 4 * $i))
      if ($utf8) {
        $cl = $b[$off]; $off++; if ($cl -band 0x80) { $off++ }
        $bl = $b[$off]; $off++; if ($bl -band 0x80) { $bl = (($bl -band 0x7f) -shl 8) -bor $b[$off]; $off++ }
        $list[$i] = [Text.Encoding]::UTF8.GetString($b, $off, $bl)
      } else {
        $cl = Read-U16 $b $off; $off += 2
        if ($cl -band 0x8000) { $cl = (($cl -band 0x7fff) -shl 16) -bor (Read-U16 $b $off); $off += 2 }
        $list[$i] = [Text.Encoding]::Unicode.GetString($b, $off, $cl * 2)
      }
    }
    $script:strings = $list
  } elseif ($type -eq 0x0180) {
    $cnt = ($csz - $hsz) / 4
    $script:resMap = for ($i = 0; $i -lt $cnt; $i++) { Read-U32 $b ($p + $hsz + 4 * $i) }
  } elseif ($type -eq 0x0102) {
    $ext = $p + $hsz
    $tag = Get-Str ([int](Read-U32 $b ($ext + 4)))
    $aStart = Read-U16 $b ($ext + 8); $aSize = Read-U16 $b ($ext + 10); $aCount = Read-U16 $b ($ext + 12)
    $attrs = @()
    for ($k = 0; $k -lt $aCount; $k++) {
      $ap = $ext + $aStart + $k * $aSize
      $nameIdx = [int](Read-U32 $b ($ap + 4))
      $rawIdx = Read-U32 $b ($ap + 8)
      $dtype = $b[$ap + 15]; $data = Read-U32 $b ($ap + 16)
      $an = Get-Str $nameIdx
      if ((-not $an) -and $nameIdx -lt $script:resMap.Count) { $an = $attrNames[[int64]$script:resMap[$nameIdx]] }
      if (-not $an -and $nameIdx -lt $script:resMap.Count) { $an = ('attr0x{0:x8}' -f $script:resMap[$nameIdx]) }
      switch ($dtype) {
        0x03 { $val = Get-Str ([int]$data) }
        0x10 { $val = [string][int]$data }
        0x11 { $val = ('0x{0:x}' -f $data) }
        0x12 { $val = [string]($data -ne 0) }
        0x01 { $val = ('@0x{0:x8}' -f $data) }
        default { if ($rawIdx -ne 0xffffffff) { $val = Get-Str ([int]$rawIdx) } else { $val = ('t{0}:0x{1:x}' -f $dtype, $data) } }
      }
      $attrs += "$an=$val"
    }
    $out.Add((' ' * (2 * $depth)) + "<$tag " + ($attrs -join ' ') + '>')
    $depth++
  } elseif ($type -eq 0x0103) { $depth-- }
  $p += $csz
}
'---MANIFEST---'
$out
