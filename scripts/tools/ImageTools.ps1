<#
  ImageTools.ps1 — read-only helpers for reverse-engineering backup images on Windows (no WSL/Python needed).
  Dot-source it:  . scripts\tools\ImageTools.ps1
    [EchoRE.BootImage]::Load(path)            Android boot/recovery image (v0-v2, MTK 512-byte headers stripped)
    [EchoRE.Util]::Gunzip(bytes)               first gzip member found in the first 1 MiB (kernel Image.gz-dtb, ramdisk)
    [EchoRE.Cpio]::Parse(bytes)                newc cpio -> list of entries (Name, Mode, Data)
    [EchoRE.Ext4]::new(path)                    ext4 image reader: .List(dir), .Walk(dir), .ReadFile(path), .Stat(path)
    [EchoRE.Fdt]::Dump(bytes, offset)           flattened device tree -> text
    [EchoRE.Util]::Strings(bytes, minLen)       printable ASCII runs
  Never writes to the images it reads.
#>
if (-not ('EchoRE.Ext4' -as [type])) {
Add-Type -TypeDefinition @'
using System; using System.Collections.Generic; using System.IO; using System.IO.Compression; using System.Text;
namespace EchoRE {
  public static class Util {
    public static int IndexOf(byte[] d, byte[] pat, int start, int end) {
      if (end > d.Length - pat.Length) end = d.Length - pat.Length;
      for (int i = start; i <= end; i++) { int j = 0; while (j < pat.Length && d[i + j] == pat[j]) j++; if (j == pat.Length) return i; }
      return -1;
    }
    public static List<int> IndexAll(byte[] d, byte[] pat) {
      var r = new List<int>(); int i = 0;
      while (true) { i = IndexOf(d, pat, i, d.Length); if (i < 0) break; r.Add(i); i++; }
      return r;
    }
    public static byte[] Slice(byte[] d, long off, long len) { if (off + len > d.Length) len = Math.Max(0, d.Length - off); var r = new byte[len]; Array.Copy(d, off, r, 0, len); return r; }
    public static byte[] Gunzip(byte[] d) { return GunzipAt(d, -1); }
    public static byte[] GunzipAt(byte[] d, int off) {
      if (off < 0) off = IndexOf(d, new byte[] { 0x1f, 0x8b, 0x08 }, 0, Math.Min(d.Length, 1 << 20));
      if (off < 0) return null;
      using (var ms = new MemoryStream(d, off, d.Length - off)) using (var gz = new GZipStream(ms, CompressionMode.Decompress)) using (var o = new MemoryStream()) {
        var buf = new byte[1 << 16]; int n;
        try { while ((n = gz.Read(buf, 0, buf.Length)) > 0) o.Write(buf, 0, n); } catch (InvalidDataException) { }
        return o.ToArray();
      }
    }
    public static List<string> Strings(byte[] d, int min) {
      var r = new List<string>(); var sb = new StringBuilder();
      for (int i = 0; i < d.Length; i++) {
        byte c = d[i];
        if ((c >= 0x20 && c < 0x7f) || c == 9) sb.Append((char)c);
        else { if (sb.Length >= min) r.Add(sb.ToString()); sb.Length = 0; }
      }
      if (sb.Length >= min) r.Add(sb.ToString());
      return r;
    }
    public static string Sha256(byte[] d) { using (var h = System.Security.Cryptography.SHA256.Create()) return BitConverter.ToString(h.ComputeHash(d)).Replace("-", "").ToLowerInvariant(); }
    public static uint BE32(byte[] d, int o) { return (uint)(d[o] << 24 | d[o + 1] << 16 | d[o + 2] << 8 | d[o + 3]); }
  }

  public class BootImage {
    public uint PageSize, KernelSize, RamdiskSize, SecondSize, HeaderVersion, DtbSize;
    public string Name, Cmdline; public byte[] Kernel, Ramdisk, Second, Dtb;
    static byte[] StripMtk(byte[] b) { if (b.Length > 512 && b[0] == 0x88 && b[1] == 0x16 && b[2] == 0x88 && b[3] == 0x58) return Util.Slice(b, 512, b.Length - 512); return b; }
    static long Align(long v, long a) { return (v + a - 1) / a * a; }
    public static BootImage Load(string path) {
      byte[] d = File.ReadAllBytes(path);
      int off = Util.IndexOf(d, Encoding.ASCII.GetBytes("ANDROID!"), 0, 8192);
      if (off < 0) throw new Exception("no ANDROID! magic");
      var b = new BootImage();
      b.KernelSize = BitConverter.ToUInt32(d, off + 8); b.RamdiskSize = BitConverter.ToUInt32(d, off + 16);
      b.SecondSize = BitConverter.ToUInt32(d, off + 24); b.PageSize = BitConverter.ToUInt32(d, off + 36);
      b.HeaderVersion = BitConverter.ToUInt32(d, off + 40);
      b.Name = Encoding.ASCII.GetString(d, off + 48, 16).TrimEnd('\0');
      b.Cmdline = (Encoding.ASCII.GetString(d, off + 64, 512).TrimEnd('\0') + " " + Encoding.ASCII.GetString(d, off + 608, 1024).TrimEnd('\0')).Trim();
      long p = off + b.PageSize;
      b.Kernel = StripMtk(Util.Slice(d, p, b.KernelSize)); p += Align(b.KernelSize, b.PageSize);
      b.Ramdisk = StripMtk(Util.Slice(d, p, b.RamdiskSize)); p += Align(b.RamdiskSize, b.PageSize);
      b.Second = Util.Slice(d, p, b.SecondSize); p += Align(b.SecondSize, b.PageSize);
      if (b.HeaderVersion == 2) { b.DtbSize = BitConverter.ToUInt32(d, off + 1648); /* v2 has recovery dtbo first */ }
      return b;
    }
  }

  public class CpioEntry { public string Name; public uint Mode; public byte[] Data; public override string ToString() { return Name; } }
  public static class Cpio {
    public static List<CpioEntry> Parse(byte[] d) {
      var r = new List<CpioEntry>(); int p = 0;
      while (p + 110 <= d.Length) {
        string magic = Encoding.ASCII.GetString(d, p, 6);
        if (magic != "070701" && magic != "070702") break;
        Func<int, uint> f = k => Convert.ToUInt32(Encoding.ASCII.GetString(d, p + 6 + k * 8, 8), 16);
        uint mode = f(1), fsize = f(6), nsize = f(11);
        string name = Encoding.ASCII.GetString(d, p + 110, (int)nsize - 1);
        int dp = (int)((p + 110 + nsize + 3) & ~3);
        if (name == "TRAILER!!!") break;
        r.Add(new CpioEntry { Name = name, Mode = mode, Data = Util.Slice(d, dp, fsize) });
        p = (int)((dp + fsize + 3) & ~3);
      }
      return r;
    }
  }

  public class Ext4Entry { public string Path; public uint Inode; public int Type; public long Size; public uint Mode; public string Link; }
  public class Ext4 : IDisposable {
    FileStream fs; public uint BlockSize, InodesPerGroup, InodeSize, DescSize; public bool Is64; uint firstDataBlock; long gdtOff;
    public Ext4(string path) {
      fs = new FileStream(path, FileMode.Open, FileAccess.Read, FileShare.Read);
      var sb = Read(1024, 1024);
      if (BitConverter.ToUInt16(sb, 56) != 0xEF53) throw new Exception("not ext4");
      BlockSize = 1024u << (int)BitConverter.ToUInt32(sb, 24);
      InodesPerGroup = BitConverter.ToUInt32(sb, 40); InodeSize = BitConverter.ToUInt16(sb, 88);
      uint incompat = BitConverter.ToUInt32(sb, 96); Is64 = (incompat & 0x80) != 0;
      DescSize = Is64 ? BitConverter.ToUInt16(sb, 254) : 32u; if (DescSize == 0) DescSize = 32;
      firstDataBlock = BitConverter.ToUInt32(sb, 20);
      gdtOff = (long)(firstDataBlock + 1) * BlockSize;
    }
    public void Dispose() { fs.Dispose(); }
    byte[] Read(long off, int len) { var b = new byte[len]; fs.Seek(off, SeekOrigin.Begin); int n = 0; while (n < len) { int k = fs.Read(b, n, len - n); if (k <= 0) break; n += k; } return b; }
    public byte[] Inode(uint ino) {
      uint g = (ino - 1) / InodesPerGroup, idx = (ino - 1) % InodesPerGroup;
      var gd = Read(gdtOff + (long)g * DescSize, (int)DescSize);
      long tbl = BitConverter.ToUInt32(gd, 8); if (Is64 && DescSize >= 64) tbl |= (long)BitConverter.ToUInt32(gd, 0x28) << 32;
      return Read(tbl * BlockSize + (long)idx * InodeSize, (int)InodeSize);
    }
    public static long Size(byte[] ino) { return BitConverter.ToUInt32(ino, 4) | ((long)BitConverter.ToUInt32(ino, 108) << 32); }
    List<long[]> Extents(byte[] node, int off) { // returns [logical, physical, len]
      var r = new List<long[]>();
      if (BitConverter.ToUInt16(node, off) != 0xF30A) return r;
      int n = BitConverter.ToUInt16(node, off + 2), depth = BitConverter.ToUInt16(node, off + 6);
      for (int i = 0; i < n; i++) {
        int e = off + 12 + i * 12;
        if (depth == 0) {
          long lb = BitConverter.ToUInt32(node, e); int len = BitConverter.ToUInt16(node, e + 4); if (len > 32768) len -= 32768; // uninit
          long pb = ((long)BitConverter.ToUInt16(node, e + 6) << 32) | BitConverter.ToUInt32(node, e + 8);
          r.Add(new long[] { lb, pb, len });
        } else {
          long leaf = ((long)BitConverter.ToUInt16(node, e + 8) << 32) | BitConverter.ToUInt32(node, e + 4);
          r.AddRange(Extents(Read(leaf * BlockSize, (int)BlockSize), 0));
        }
      }
      return r;
    }
    void Indirect(long blk, int level, List<long> outBlocks, long max) {
      if (blk == 0 || outBlocks.Count >= max) return;
      var b = Read(blk * BlockSize, (int)BlockSize);
      for (int i = 0; i < BlockSize / 4 && outBlocks.Count < max; i++) {
        long p = BitConverter.ToUInt32(b, i * 4);
        if (level == 0) outBlocks.Add(p); else Indirect(p, level - 1, outBlocks, max);
      }
    }
    public byte[] Data(byte[] ino) {
      long size = Size(ino); uint flags = BitConverter.ToUInt32(ino, 32);
      if ((flags & 0x10000000) != 0) return Util.Slice(ino, 40, Math.Min(size, 60)); // inline data (first 60 bytes only)
      var outp = new byte[size];
      if ((flags & 0x80000) != 0) {
        foreach (var ex in Extents(ino, 40)) {
          long lofs = ex[0] * BlockSize; if (lofs >= size) continue;
          long len = Math.Min(ex[2] * BlockSize, size - lofs);
          var chunk = Read(ex[1] * BlockSize, (int)len); Array.Copy(chunk, 0, outp, lofs, chunk.Length);
        }
      } else {
        long nblk = (size + BlockSize - 1) / BlockSize; var blocks = new List<long>();
        for (int i = 0; i < 12 && blocks.Count < nblk; i++) blocks.Add(BitConverter.ToUInt32(ino, 40 + i * 4));
        Indirect(BitConverter.ToUInt32(ino, 88), 0, blocks, nblk); Indirect(BitConverter.ToUInt32(ino, 92), 1, blocks, nblk); Indirect(BitConverter.ToUInt32(ino, 96), 2, blocks, nblk);
        for (int i = 0; i < blocks.Count; i++) { long lofs = (long)i * BlockSize; int len = (int)Math.Min(BlockSize, size - lofs); if (blocks[i] == 0) continue; Array.Copy(Read(blocks[i] * BlockSize, len), 0, outp, lofs, len); }
      }
      return outp;
    }
    public string LinkTarget(byte[] ino) {
      long size = Size(ino); uint flags = BitConverter.ToUInt32(ino, 32);
      if (size < 60 && (flags & 0x80000) == 0) return Encoding.UTF8.GetString(ino, 40, (int)size);
      return Encoding.UTF8.GetString(Data(ino));
    }
    public List<Ext4Entry> ListInode(uint dirIno, string prefix) {
      var r = new List<Ext4Entry>(); var d = Data(Inode(dirIno)); int p = 0;
      while (p + 8 <= d.Length) {
        uint ino = BitConverter.ToUInt32(d, p); int rec = BitConverter.ToUInt16(d, p + 4); int nl = d[p + 6]; int ft = d[p + 7];
        if (rec < 8) break;
        if (ino != 0 && nl > 0) {
          string nm = Encoding.UTF8.GetString(d, p + 8, nl);
          if (nm != "." && nm != "..") {
            var ii = Inode(ino); var e = new Ext4Entry { Path = prefix + "/" + nm, Inode = ino, Type = ft, Size = Size(ii), Mode = BitConverter.ToUInt16(ii, 0) };
            if (ft == 7) e.Link = LinkTarget(ii);
            r.Add(e);
          }
        }
        p += rec;
      }
      return r;
    }
    public uint Resolve(string path) {
      uint ino = 2; foreach (var part in path.Split(new[] { '/' }, StringSplitOptions.RemoveEmptyEntries)) {
        uint next = 0; foreach (var e in ListInode(ino, "")) if (e.Path == "/" + part) { next = e.Inode; break; }
        if (next == 0) return 0; ino = next;
      }
      return ino;
    }
    public List<Ext4Entry> List(string dir) { uint i = Resolve(dir); if (i == 0) return new List<Ext4Entry>(); return ListInode(i, dir.TrimEnd('/')); }
    public List<Ext4Entry> Walk(string dir) {
      var all = new List<Ext4Entry>(); var st = new Stack<Ext4Entry>();
      foreach (var e in List(dir)) st.Push(e);
      while (st.Count > 0) { var e = st.Pop(); all.Add(e); if (e.Type == 2 && e.Path.Length < 400) foreach (var c in ListInode(e.Inode, e.Path)) st.Push(c); }
      return all;
    }
    public byte[] ReadFile(string path) { uint i = Resolve(path); if (i == 0) return null; return Data(Inode(i)); }
  }

  // LZMA "alone" (.lzma) decoder, after the public-domain LZMA specification (LzmaSpec). Used for MTK/Amazon recovery ramdisks.
  public static class Lzma {
    class RC { public uint Range = 0xFFFFFFFF, Code; public byte[] B; public int P;
      public RC(byte[] b, int p) { B = b; P = p + 1; for (int i = 0; i < 4; i++) Code = (Code << 8) | B[P++]; }
      void Norm() { if (Range < (1u << 24)) { Range <<= 8; Code = (Code << 8) | (P < B.Length ? B[P++] : (byte)0); } }
      public uint Direct(int n) { uint r = 0; do { Range >>= 1; Code -= Range; uint t = 0 - (Code >> 31); Code += Range & t; Norm(); r <<= 1; r += t + 1; } while (--n > 0); return r; }
      public uint Bit(ushort[] p, int i) { uint v = p[i], bound = (Range >> 11) * v; uint s;
        if (Code < bound) { v += ((1u << 11) - v) >> 5; Range = bound; s = 0; } else { v -= v >> 5; Code -= bound; Range -= bound; s = 1; }
        p[i] = (ushort)v; Norm(); return s; }
      public uint Tree(ushort[] p, int off, int n) { uint m = 1; for (int i = 0; i < n; i++) m = (m << 1) + Bit(p, off + (int)m); return m - (1u << n); }
      public uint Rev(ushort[] p, int off, int n) { uint m = 1, s = 0; for (int i = 0; i < n; i++) { uint b = Bit(p, off + (int)m); m <<= 1; m += b; s |= b << i; } return s; }
    }
    static ushort[] P(int n) { var a = new ushort[n]; for (int i = 0; i < n; i++) a[i] = 1024; return a; }
    class Len { ushort[] ch = P(2), low = P(16 << 3), mid = P(16 << 3), high = P(256);
      public uint Dec(RC rc, int ps) { if (rc.Bit(ch, 0) == 0) return rc.Tree(low, ps << 3, 3); if (rc.Bit(ch, 1) == 0) return 8 + rc.Tree(mid, ps << 3, 3); return 16 + rc.Tree(high, 0, 8); } }
    public static byte[] Decode(byte[] d) {
      int props = d[0]; int lc = props % 9; props /= 9; int lp = props % 5, pb = props / 5;
      long size = BitConverter.ToInt64(d, 5); var rc = new RC(d, 13);
      var outp = new List<byte>(size > 0 ? (int)Math.Min(size, 1 << 28) : 1 << 24);
      var lit = P(0x300 << (lc + lp)); var isMatch = P(12 << 4); var isRep = P(12); var g0 = P(12); var g1 = P(12); var g2 = P(12); var rep0L = P(12 << 4);
      var slot = P(4 << 6); var posDec = P(115); var align = P(16); var lenD = new Len(); var repD = new Len();
      uint r0 = 0, r1 = 0, r2 = 0, r3 = 0; int state = 0;
      while (size < 0 || outp.Count < size) {
        int ps = outp.Count & ((1 << pb) - 1);
        if (rc.Bit(isMatch, (state << 4) + ps) == 0) {
          int prev = outp.Count > 0 ? outp[outp.Count - 1] : 0; int ls = ((outp.Count & ((1 << lp) - 1)) << lc) + (prev >> (8 - lc)); int b = 0x300 * ls; uint sym = 1;
          if (state >= 7) { int mb = outp[outp.Count - (int)r0 - 1];
            do { uint mbit = (uint)(mb >> 7) & 1; mb <<= 1; uint bit = rc.Bit(lit, b + (int)(((1 + mbit) << 8) + sym)); sym = (sym << 1) | bit; if (mbit != bit) break; } while (sym < 0x100); }
          while (sym < 0x100) sym = (sym << 1) | rc.Bit(lit, b + (int)sym);
          outp.Add((byte)(sym - 0x100)); state = state < 4 ? 0 : (state < 10 ? state - 3 : state - 6); continue;
        }
        uint len;
        if (rc.Bit(isRep, state) != 0) {
          if (rc.Bit(g0, state) == 0) { if (rc.Bit(rep0L, (state << 4) + ps) == 0) { state = state < 7 ? 9 : 11; outp.Add(outp[outp.Count - (int)r0 - 1]); continue; } }
          else { uint dist; if (rc.Bit(g1, state) == 0) dist = r1; else { if (rc.Bit(g2, state) == 0) dist = r2; else { dist = r3; r3 = r2; } r2 = r1; } r1 = r0; r0 = dist; }
          len = repD.Dec(rc, ps); state = state < 7 ? 8 : 11;
        } else {
          r3 = r2; r2 = r1; r1 = r0; len = lenD.Dec(rc, ps); state = state < 7 ? 7 : 10;
          int lst = (int)Math.Min(len, 3); uint sl = rc.Tree(slot, lst << 6, 6);
          if (sl < 4) r0 = sl; else { int nd = (int)(sl >> 1) - 1; uint dist = (2 | (sl & 1)) << nd;
            if (sl < 14) dist += rc.Rev(posDec, (int)(dist - sl), nd); else { dist += rc.Direct(nd - 4) << 4; dist += rc.Rev(align, 0, 4); } r0 = dist; }
          if (r0 == 0xFFFFFFFF) break;
        }
        len += 2; int src = outp.Count - (int)r0 - 1; if (src < 0) throw new Exception("lzma: bad distance");
        for (uint i = 0; i < len && (size < 0 || outp.Count < size); i++) outp.Add(outp[src + (int)i]);
      }
      return outp.ToArray();
    }
  }

  public static class Fdt {
    public static string Dump(byte[] d, int o) {
      if (Util.BE32(d, o) != 0xd00dfeed) return null;
      int ts = (int)Util.BE32(d, o + 4), st = o + (int)Util.BE32(d, o + 8), ss = o + (int)Util.BE32(d, o + 12);
      var sb = new StringBuilder(); var path = new List<string>(); int p = st;
      while (p < o + ts) {
        uint tok = Util.BE32(d, p); p += 4;
        if (tok == 1) { int e = p; while (d[e] != 0) e++; string nm = Encoding.ASCII.GetString(d, p, e - p); path.Add(nm); sb.AppendLine("/" + string.Join("/", path.ToArray()).TrimStart('/')); p = o + ((e - o + 4) & ~3); }
        else if (tok == 2) { if (path.Count > 0) path.RemoveAt(path.Count - 1); }
        else if (tok == 3) {
          int len = (int)Util.BE32(d, p), no = (int)Util.BE32(d, p + 4); p += 8;
          int e = ss + no; while (d[e] != 0) e++; string pn = Encoding.ASCII.GetString(d, ss + no, e - ss - no);
          sb.Append("    ").Append(pn).Append(" = ").AppendLine(Val(d, p, len)); p = o + ((p - o + len + 3) & ~3);
        }
        else if (tok == 4) continue; else break;
      }
      return sb.ToString();
    }
    static string Val(byte[] d, int p, int len) {
      if (len == 0) return "<empty>";
      bool str = d[p + len - 1] == 0 && len > 1; for (int i = p; i < p + len - 1 && str; i++) { byte c = d[i]; if (c != 0 && (c < 0x20 || c > 0x7e)) str = false; if (c == 0 && i > p && d[i - 1] == 0) str = false; }
      if (str && d[p] != 0) return "\"" + Encoding.ASCII.GetString(d, p, len - 1).Replace("\0", "\",\"") + "\"";
      if (len % 4 == 0) { var sb = new StringBuilder("<"); for (int i = 0; i < len && i < 256; i += 4) sb.Append(i > 0 ? " " : "").Append("0x" + Util.BE32(d, p + i).ToString("x")); if (len > 256) sb.Append(" ..."); return sb.Append(">").ToString(); }
      return "[" + BitConverter.ToString(d, p, Math.Min(len, 64)) + "]";
    }
  }
}
'@
}
