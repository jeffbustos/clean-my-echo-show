<#
  make_grain.ps1 — generate the Space Black brushed-titanium grain overlay (transparent PNG, white streaks).
  Deterministic (fixed seed), so the asset can always be rebuilt identically.
  Usage: powershell -ExecutionPolicy Bypass -File make_grain.ps1 [-Width 960] [-Height 480] [-MeanAlpha 0.025] [-Out ..\assets\grain_brushed_960x480.png]
#>
param([int]$Width = 960, [int]$Height = 480, [double]$MeanAlpha = 0.025, [int]$Seed = 7, [string]$Out = "$PSScriptRoot\..\assets\grain_brushed_960x480.png")
Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition @'
using System; using System.Drawing; using System.Drawing.Imaging; using System.Runtime.InteropServices;
public static class Grain {
  public static void Make(int w, int h, double meanAlpha, int seed, string path) {
    var rnd = new Random(seed);
    var a = new double[w * h];
    // per-pixel gaussian-ish noise plus a per-row offset (brushed bands)
    for (int y = 0; y < h; y++) {
      double row = (rnd.NextDouble() - 0.5) * 0.35;
      for (int x = 0; x < w; x++) a[y * w + x] = (rnd.NextDouble() + rnd.NextDouble() + rnd.NextDouble() - 1.5) + row;
    }
    // long horizontal box blur, three passes, wraps at the edges so the texture tiles horizontally
    int r = 40; var tmp = new double[w];
    for (int pass = 0; pass < 3; pass++)
      for (int y = 0; y < h; y++) {
        double s = 0; for (int k = -r; k <= r; k++) s += a[y * w + ((k % w) + w) % w];
        for (int x = 0; x < w; x++) { tmp[x] = s / (2 * r + 1); s += a[y * w + (x + r + 1) % w] - a[y * w + ((x - r) % w + w) % w]; }
        for (int x = 0; x < w; x++) a[y * w + x] = tmp[x];
      }
    // light vertical smoothing (1-2-1) so streaks aren't single-pixel aliased
    var b = (double[])a.Clone();
    for (int y = 1; y < h - 1; y++) for (int x = 0; x < w; x++) b[y * w + x] = 0.25 * a[(y - 1) * w + x] + 0.5 * a[y * w + x] + 0.25 * a[(y + 1) * w + x];
    // normalise to mean/stdev, map to alpha around meanAlpha
    double mean = 0, sq = 0; foreach (var v in b) { mean += v; } mean /= b.Length; foreach (var v in b) sq += (v - mean) * (v - mean);
    double sd = Math.Sqrt(sq / b.Length);
    var bmp = new Bitmap(w, h, PixelFormat.Format32bppArgb);
    var data = bmp.LockBits(new Rectangle(0, 0, w, h), ImageLockMode.WriteOnly, PixelFormat.Format32bppArgb);
    var bytes = new byte[w * h * 4];
    for (int i = 0; i < b.Length; i++) {
      double z = (b[i] - mean) / sd;                       // ~N(0,1)
      double al = meanAlpha * (1.0 + 0.55 * z);             // brighter and darker streaks around the mean
      int A = (int)Math.Round(Math.Max(0, Math.Min(0.10, al)) * 255);
      bytes[i * 4 + 0] = 255; bytes[i * 4 + 1] = 255; bytes[i * 4 + 2] = 255; bytes[i * 4 + 3] = (byte)A;  // BGRA, white
    }
    Marshal.Copy(bytes, 0, data.Scan0, bytes.Length); bmp.UnlockBits(data);
    bmp.Save(path, ImageFormat.Png); bmp.Dispose();
  }
}
'@
$full = [IO.Path]::GetFullPath($Out)
[Grain]::Make($Width, $Height, $MeanAlpha, $Seed, $full)
'{0} ({1:N0} B)' -f $full, (Get-Item $full).Length
