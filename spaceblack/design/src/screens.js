// Space Black full preview set. screens.html?s=<id> renders one 960 x 480 screen; tools/render_all.mjs renders every id.
// All data is sample data. Reference originals are listed per screen in DESIGN.md Part 6.
(function () {
  var I = window.icon;
  var T = '3:41';
  function hdr(title, right) { return '<span class="hdr heading">' + title + '</span>' + (right === false ? '' : '<span class="hdr-time">' + (right || T) + '</span>'); }
  function nav(on) {
    var n = [['back', 372], ['homeNav', 480], ['recentsNav', 580]];
    return n.map(function (x, i) { return '<div class="nav' + (on === i ? ' on' : '') + '" style="left:' + (x[1] - 28) + 'px">' + I(x[0], 30, 'c2') + '</div>'; }).join('');
  }
  function panel(x, y, w, h, inner, extra) { return '<div class="panel" style="left:' + x + 'px;top:' + y + 'px;width:' + w + 'px;height:' + h + 'px;' + (extra || '') + '">' + (inner || '') + '</div>'; }
  function abs(x, y, html, style) { return '<div style="position:absolute;left:' + x + 'px;top:' + y + 'px;' + (style || '') + '">' + html + '</div>'; }
  function slider(pct) { return '<div class="slider"><i style="width:' + pct + '%"></i><b style="left:' + pct + '%"></b></div>'; }
  function sw(on) { return '<div class="sw' + (on ? ' on' : '') + '"></div>'; }
  function mark(text, prop) { return '<div class="mark' + (prop ? ' prop' : '') + '">' + text + '</div>'; }
  var SAMPLE = mark('Sample data');

  // ---------- Home and its overlays ----------
  var TICK = [['Indexes', [['SPX', '+0.84%', 1], ['DJI', '+0.32%', 1], ['NDX', '+1.12%', 1], ['RUT', '−0.24%', 0], ['VIX', '−1.42%', 0]]],
              ['Crypto', [['BTC', '+1.20%', 1], ['ETH', '+2.14%', 1], ['SOL', '−0.82%', 0], ['XRP', '+0.91%', 1], ['ADA', '+1.42%', 1]]],
              ['Stocks', [['NVDA', '+1.32%', 1], ['AMZN', '−0.42%', 0], ['GOOGL', '+0.67%', 1], ['SOFI', '+2.18%', 1], ['BAC', '−0.31%', 0]]]];
  function ticker(offset) {
    var s = '';
    TICK.forEach(function (g) {
      s += '<span style="font-size:13px;font-weight:700;letter-spacing:2.6px;text-transform:uppercase;color:var(--text-3);margin:0 22px 0 18px">' + g[0] + '</span>';
      g[1].forEach(function (t) { s += '<span style="margin-right:30px;font-size:20px;font-weight:500">' + t[0] + ' <span class="' + (t[2] ? 'up' : 'dn') + '" style="font-weight:400">' + t[1] + '</span></span>'; });
    });
    return '<div style="position:absolute;left:28px;top:396px;width:904px;height:56px;border-radius:16px;background:rgba(255,255,255,0.045);overflow:hidden;' +
      '-webkit-mask-image:linear-gradient(90deg,transparent 0,#000 56px,#000 848px,transparent 904px)">' +
      '<div style="position:absolute;top:0;height:56px;left:' + (offset || -120) + 'px;white-space:nowrap;display:flex;align-items:center">' + s + s + '</div></div>';
  }
  function homeBase(o) {
    o = o || {};
    var clockColor = o.aod ? 'color:#8E8E93' : '';
    var h = '';
    h += abs(40, 30, '<div style="font-size:30px;font-weight:500' + (o.aod ? ';color:#8E8E93' : '') + '">Thursday</div><div style="font-size:20px;margin-top:4px" class="c3">November 26</div>');
    if (!o.aod) h += abs(560, 26, '<div class="row" style="justify-content:flex-end;gap:12px">' + I(o.night ? 'nightCloud' : 'partly', 44, 'c2') + '<span style="font-size:48px;font-weight:500;line-height:1">42°</span></div>' +
      '<div style="font-size:19px;margin-top:6px" class="c2">Partly Cloudy</div><div style="font-size:17px;margin-top:2px" class="c3">H: 48°  L: 35°</div>', 'width:360px;text-align:right');
    h += abs(0, 72, '<span class="' + (o.aod ? '' : 'silver') + '" style="' + clockColor + '">3:41</span>', 'width:960px;text-align:center;font-size:212px;font-weight:500;letter-spacing:-6px;line-height:1.08');
    var line = o.timer ? '<span>AM · Alarm 7:30 AM</span><span style="margin:0 14px" class="c3">|</span>' + I('clock', 20, 'c2') + '<span style="margin-left:8px">Kitchen Timer 04:32</span>' : 'AM · Alarm 7:30 AM';
    if (!o.noAlarm) h += abs(0, 312, '<div class="row" style="justify-content:center">' + line + '</div>', 'width:960px;font-size:22px;color:' + (o.aod ? '#6E6E73' : 'var(--text-2)'));
    if (!o.aod && !o.noTicker) h += ticker(o.tickOffset);
    return h;
  }
  function lightbar(state) {
    var colors = 'linear-gradient(90deg, transparent 2%, #6F86C9 25%, #9FC7E0 50%, #9A86D6 75%, transparent 98%)';
    var wave = '';
    if (state === 'listen' || state === 'speak') {
      wave = '<svg width="520" height="70" viewBox="0 0 520 70" style="position:absolute;left:220px;top:383px" fill="none" stroke-linecap="round">' +
        '<defs><linearGradient id="wg" x1="0" x2="1"><stop offset="0" stop-color="#7C93D3" stop-opacity="0"/><stop offset=".3" stop-color="#8FB4DC"/><stop offset=".55" stop-color="#B9DDEB"/><stop offset=".78" stop-color="#A28FDA"/><stop offset="1" stop-color="#A28FDA" stop-opacity="0"/></linearGradient></defs>' +
        '<path d="M0 50 C40 50 60 44 80 44 S110 54 130 46 S160 30 180 44 S205 16 225 34 S245 6 260 30 S280 4 298 34 S322 16 340 40 S370 30 390 44 S430 52 450 46 S500 50 520 50" stroke="url(#wg)" stroke-width="3.2"/>' +
        '<path d="M60 50 C100 50 120 40 150 48 S190 40 215 46 S250 26 270 42 S305 36 330 46 S380 48 460 50" stroke="url(#wg)" stroke-width="2" opacity=".55"/></svg>';
    } else if (state === 'process') {
      wave = '<div style="position:absolute;left:250px;top:430px;width:460px;height:3px;border-radius:2px;background:linear-gradient(90deg,transparent,#9FC7E0 35%,#E6F1F7 50%,#9FC7E0 65%,transparent)"></div>';
    }
    var glow = '<div style="position:absolute;left:0;right:0;bottom:0;height:150px;background:radial-gradient(60% 100% at 50% 100%, rgba(120,140,210,0.28), rgba(140,120,210,0.10) 45%, transparent 75%)"></div>' +
      '<div style="position:absolute;left:40px;right:40px;top:446px;height:3px;border-radius:2px;background:' + colors + ';opacity:.9;box-shadow:0 0 14px rgba(150,170,230,0.6)"></div>';
    return glow + wave;
  }
  function voice(state, text, sub) {
    var mid = '';
    if (state === 'success') mid = abs(458, 386, I('checkCircle', 44, '', '#A4BCAE'));
    if (state === 'error') mid = abs(458, 386, I('alertCircle', 44, '', '#D4A0A5'));
    return '<div style="position:absolute;inset:0;background:rgba(6,6,8,0.18)"></div>' + lightbar(state) + mid +
      abs(0, 338, '<div style="font-size:24px;font-weight:500">' + text + '</div>' + (sub ? '<div class="c3" style="font-size:17px;margin-top:4px">' + sub + '</div>' : ''), 'width:960px;text-align:center;top:' + (sub ? 296 : 308) + 'px');
  }

  var S = {};
  S.home = { title: 'Home', html: function () { return homeBase() + SAMPLE; } };
  S['home-timer'] = { title: 'Home with running timer', html: function () { return homeBase({ timer: true, tickOffset: -560 }) + SAMPLE; } };
  S['voice-listen'] = { title: 'Voice: listening', html: function () { return homeBase({ noTicker: true, noAlarm: true }) + voice('listen', 'Listening…'); } };
  S['voice-process'] = { title: 'Voice: processing', html: function () { return homeBase({ noTicker: true, noAlarm: true }) + voice('process', 'Set an alarm for 7 tomorrow'); } };
  S['voice-speak'] = { title: 'Voice: speaking', html: function () { return homeBase({ noTicker: true, noAlarm: true }) + voice('speak', 'Your alarm is set for 7:00 AM.', 'Tomorrow morning'); } };
  S['voice-success'] = { title: 'Voice: success', html: function () { return homeBase({ noTicker: true, noAlarm: true }) + voice('success', 'Alarm set for 7:00 AM.'); } };
  S['voice-error'] = { title: 'Voice: error', html: function () { return homeBase({ noTicker: true, noAlarm: true }) + voice('error', 'Unable to connect. Try again.'); } };
  S.aod = { title: 'Always-On Display', bg: 'aod', html: function () { return homeBase({ aod: true }); } };
  S.night = { title: 'Night Mode (proposed)', bg: 'night', html: function () {
    return abs(0, 118, '3:41', 'width:960px;text-align:center;font-size:190px;font-weight:400;letter-spacing:-5px;line-height:1;color:#6A5D57') +
      abs(0, 330, 'Alarm 7:30 AM', 'width:960px;text-align:center;font-size:21px;color:#4E4643') + mark('Proposed · not in references', 1); } };

  S.music = { title: 'Now Playing', html: function () {
    var art = '<svg width="252" height="252" viewBox="0 0 252 252" style="position:absolute;left:24px;top:24px;border-radius:14px"><defs><linearGradient id="sky" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#4A5768"/><stop offset="1" stop-color="#6E6670"/></linearGradient></defs>' +
      '<rect width="252" height="252" fill="url(#sky)"/><circle cx="130" cy="108" r="46" fill="#CDB9A2"/><path d="M0 200 L70 120 L120 170 L170 110 L252 190 V252 H0z" fill="#27303B"/><path d="M0 220 L90 175 L170 210 L252 185 V252 H0z" fill="#1D242D"/></svg>';
    var r = '<div style="position:absolute;left:312px;top:30px;right:30px">' +
      '<div style="font-size:40px;font-weight:600">Track Title</div><div class="c2" style="font-size:22px;margin-top:4px">Artist Name</div><div class="c3" style="font-size:18px;margin-top:2px">Album Name</div>' +
      '<div style="margin-top:22px">' + slider(38) + '</div><div class="row c3" style="justify-content:space-between;font-size:16px;margin-top:8px"><span>1:24</span><span>3:42</span></div>' +
      '<div class="row" style="justify-content:center;gap:58px;margin-top:4px">' + I('prev', 40) + I('pause', 48) + I('next', 40) + '</div>' +
      '<div class="row" style="gap:16px;margin-top:16px">' + I('speaker', 26, 'c2') + slider(40) + '<span class="c2" style="font-size:18px;width:48px;text-align:right">40%</span></div></div>';
    return hdr('Now Playing') + panel(28, 76, 904, 300, art + r) + SAMPLE; } };

  S.smarthome = { title: 'Smart Home', html: function () {
    var d = [['bulb', 'Bedroom Lights', '75%', 1], ['bulb', 'Living Room', 'Off', 0], ['thermo', 'Thermostat', '70°', 2], ['plug', 'Smart Plug', 'On', 1], ['tv', 'TV', 'Off', 0], ['bulb', 'All Lights', 'Turn Off', 2]];
    var h = '';
    d.forEach(function (x, i) {
      var col = i % 3, row = Math.floor(i / 3), on = x[3] === 1, neutral = x[3] === 2;
      var c = on ? 'var(--warm)' : neutral ? 'var(--text-2)' : 'var(--text-3)';
      h += '<div style="position:absolute;left:' + (24 + col * 290) + 'px;top:' + (24 + row * 132) + 'px;width:274px;height:120px;border-radius:16px;background:' + (on ? 'rgba(255,255,255,0.085)' : 'rgba(255,255,255,0.04)') + '">' +
        abs(18, 16, I(x[0], 38, '', c)) + abs(130, 20, x[2], 'width:126px;text-align:right;font-size:19px;color:' + c) +
        abs(18, 78, x[1], 'font-size:21px;font-weight:500;color:' + (on || neutral ? 'var(--text)' : 'var(--text-2)')) + '</div>';
    });
    return hdr('Smart Home') + panel(28, 76, 904, 300, h) + SAMPLE; } };

  var APPS = [['Music', '#4E7A5C', 'music'], ['Video', '#7E4A4A', 'play'], ['Home', '#4F6B84', 'home'], ['Browser', '#86684A', 'search'], ['Media', '#8A7448', 'disc'],
              ['Clock', '#5E6066', 'clock'], ['Store', '#5B7350', 'download'], ['Weather', '#56688A', 'cloud'], ['Files', '#4F6F86', 'layers'], ['Settings', '#5D5E64', 'gear']];
  function appTile(a, x, y, dim, lit) {
    return '<div style="position:absolute;left:' + x + 'px;top:' + y + 'px;width:150px;text-align:center;opacity:' + (dim ? 0.32 : 1) + '">' +
      '<div style="width:76px;height:76px;margin:0 auto;border-radius:20px;background:' + a[1] + ';display:flex;align-items:center;justify-content:center;filter:brightness(0.8) saturate(0.85);' + (lit ? 'box-shadow:0 0 0 2px rgba(255,255,255,0.35)' : '') + '">' + I(a[2], 38, '', '#EDEDF0') + '</div>' +
      '<div style="font-size:18px;margin-top:10px" class="c2">' + a[0] + '</div></div>';
  }
  function drawer(ctx) {
    var h = '';
    APPS.forEach(function (a, i) { h += appTile(a, 30 + (i % 5) * 170, 26 + Math.floor(i / 5) * 140, ctx && i !== 0, ctx && i === 0); });
    h += '<div class="row" style="position:absolute;left:0;right:0;top:312px;justify-content:center;gap:8px"><i style="width:7px;height:7px;border-radius:50%;background:var(--text-2)"></i><i style="width:7px;height:7px;border-radius:50%;background:#55565C"></i></div>';
    return h;
  }
  S.drawer = { title: 'App drawer', html: function () { return hdr('Applications') + panel(28, 76, 904, 332, drawer()) + nav() + mark('Sample apps · placeholder icons'); } };
  S['drawer-context'] = { title: 'App context menu', html: function () {
    var rows = [['grid4', 'Edit Home Screen'], ['eyeOff', 'Hide App'], ['info', 'App Info'], ['trash', 'Uninstall', 1]];
    var m = rows.map(function (r, i) {
      return '<div class="row" style="height:68px;padding:0 22px;gap:16px;font-size:22px;' + (i ? 'border-top:1px solid var(--line);' : '') + 'color:' + (r[2] ? '#D59BA2' : 'var(--text)') + '">' + I(r[0], 26, '', r[2] ? '#D59BA2' : 'var(--text-2)') + r[1] + '</div>';
    }).join('');
    return hdr('Applications') + panel(28, 76, 904, 332, drawer(true)) + nav() +
      '<div style="position:absolute;left:200px;top:96px;width:346px;border-radius:18px;background:rgba(60,61,67,0.98);border:1px solid rgba(255,255,255,0.09);box-shadow:0 14px 40px rgba(0,0,0,0.5);z-index:5">' + m + '</div>' + mark('Sample apps · placeholder icons'); } };

  S.quick = { title: 'Quick Controls', html: function () {
    var t = [['wifi', 'Wi-Fi', 1], ['bluetooth', 'Bluetooth', 1], ['brightAuto', 'Auto Bright', 1], ['bellOff', 'Silent Mode', 0]];
    var h = t.map(function (x, i) {
      return '<div style="position:absolute;left:' + (24 + i * 218) + 'px;top:32px;width:202px">' +
        '<div style="height:92px;border-radius:18px;display:flex;align-items:center;justify-content:center;background:' + (x[2] ? 'var(--tile-on)' : 'var(--tile)') + '">' + I(x[0], 34, '', x[2] ? 'var(--text)' : 'var(--text-2)') + '</div>' +
        '<div style="text-align:center;font-size:20px;margin-top:10px" class="c2">' + x[1] + '</div></div>';
    }).join('');
    h += '<div class="row" style="position:absolute;left:28px;right:28px;top:196px;height:44px;gap:22px">' + I('sun', 30, 'c2') + slider(65) + '<span class="c2" style="font-size:20px;width:54px;text-align:right">65%</span></div>';
    h += '<div class="row" style="position:absolute;left:28px;right:28px;top:272px;height:44px;gap:22px">' + I('speaker', 30, 'c2') + slider(40) + '<span class="c2" style="font-size:20px;width:54px;text-align:right">40%</span></div>';
    // Taller panel with the handle near the bottom edge, sliders 24 px under the tile labels, bell beside Power (owner, 2026-11-29)
    return hdr('Quick Controls', false) + abs(702, 28, '<span style="font-size:26px;font-weight:600">' + T + '</span>' + I('bell', 28, 'c2') + I('power', 28, 'c2'), 'display:flex;gap:18px;align-items:center;width:218px;justify-content:flex-end') +
      panel(28, 76, 904, 372, h) + '<div style="position:absolute;left:450px;top:462px;width:60px;height:6px;border-radius:3px;background:rgba(189,189,195,0.4)"></div>' + SAMPLE; } };

  S.alarms = { bg: 'full', title: 'Alarm list', html: function () {
    function row(y, t, label, days, on) {
      return '<div style="position:absolute;left:20px;right:20px;top:' + y + 'px;height:88px;border-radius:16px;background:rgba(255,255,255,0.045)">' +
        abs(26, 10, '<span style="font-size:56px;font-weight:500;letter-spacing:-1px' + (on ? '' : ';color:var(--text-3)') + '">' + t + '</span><span style="font-size:20px;margin-left:8px" class="c3">AM</span>') +
        abs(260, 18, '<div style="font-size:23px;font-weight:500' + (on ? '' : ';color:var(--text-2)') + '">' + label + '</div><div class="c3" style="font-size:18px;margin-top:2px">' + days + '</div>') +
        abs(788, 25, sw(on)) + '</div>';
    }
    var h = row(20, '7:30', 'Work', 'Mon – Fri', 1) + row(120, '9:00', 'Weekend', 'Sat – Sun', 0) +
      '<div class="row" style="position:absolute;left:20px;right:20px;top:222px;height:58px;border-radius:16px;background:rgba(255,255,255,0.035);justify-content:center;gap:10px;font-size:20px">' + I('plus', 22, 'c2') + 'Add Alarm</div>';
    return hdr('Alarms') + panel(28, 76, 904, 332, h) + nav() + SAMPLE; } };

  S['alarm-edit'] = { bg: 'full', title: 'Alarm editor', html: function () {
    var wheel = abs(24, 30, '<div style="position:absolute;left:0;top:64px;width:392px;height:76px;border-radius:14px;background:rgba(255,255,255,0.07)"></div>' +
      '<div class="row" style="position:relative;justify-content:center;gap:28px;font-weight:500">' +
      '<div style="text-align:center"><div class="c3" style="font-size:30px;height:64px;line-height:64px">06</div><div style="font-size:54px;height:76px;line-height:76px">07</div><div class="c3" style="font-size:30px;height:64px;line-height:64px">08</div></div>' +
      '<div style="font-size:46px;color:var(--text-3)">:</div>' +
      '<div style="text-align:center"><div class="c3" style="font-size:30px;height:64px;line-height:64px">29</div><div style="font-size:54px;height:76px;line-height:76px">30</div><div class="c3" style="font-size:30px;height:64px;line-height:64px">31</div></div>' +
      '<div style="text-align:center;margin-left:18px"><div style="font-size:22px;height:64px"></div><div style="font-size:26px;height:76px;line-height:76px">AM</div><div class="c3" style="font-size:22px;height:64px;line-height:64px">PM</div></div></div>', 'width:392px');
    var chips = '<div class="row" style="position:absolute;left:24px;right:24px;top:236px;justify-content:space-between">' +
      'MTWTFSS'.split('').map(function (d, i) { return '<div class="chip' + (i < 5 ? ' on' : '') + '">' + d + '</div>'; }).join('') + '</div>';
    var rows = [['Label', 'Work', 1], ['Sound', 'Chimes', 1], ['Snooze', '9 min', 1], ['Vibration', null, 0]];
    var right = rows.map(function (r, i) {
      return '<div class="row" style="position:absolute;left:26px;right:26px;top:' + (16 + i * 68) + 'px;height:68px;' + (i ? 'border-top:1px solid var(--line);' : '') + 'font-size:21px">' +
        '<span class="c2">' + r[0] + '</span><span style="flex:1"></span>' + (r[1] ? r[1] + I('chev', 18, 'chev c3') : sw(0)) + '</div>';
    }).join('');
    return hdr('Edit Alarm') + panel(28, 76, 440, 332, wheel + chips) + panel(492, 76, 440, 332, right) +
      '<div class="btn l">Cancel</div><div class="btn r primary">Save</div>' + nav() + SAMPLE; } };

  S['alarm-wake'] = { title: 'Alarm wake-up', html: function () {
    return hdr('Alarm', '<span style="font-size:20px;font-weight:500;color:var(--text-2)">Thursday, November 26</span>') +
      abs(0, 70, 'Work', 'width:960px;text-align:center;font-size:26px;color:var(--text-2)') +
      abs(0, 104, '<span class="silver" style="font-size:196px;font-weight:500;letter-spacing:-6px;line-height:1">7:30</span><span class="c2" style="font-size:34px;margin-left:16px">AM</span>', 'width:960px;text-align:center') +
      '<div class="btn" style="left:56px;top:330px;width:412px;height:84px;border-radius:20px;font-size:26px;font-weight:600">Snooze <small>(9 Min)</small></div>' +
      '<div class="btn danger" style="left:492px;top:330px;width:412px;height:84px;border-radius:20px;font-size:26px;font-weight:600">Stop Alarm</div>' + SAMPLE; } };

  S.timer = { bg: 'full', title: 'Timer', html: function () {
    var h = abs(0, 22, 'Kitchen Timer', 'width:904px;text-align:center;font-size:22px;color:var(--text-2)') +
      abs(0, 52, '<span class="silver">04:32</span>', 'width:904px;text-align:center;font-size:160px;font-weight:500;letter-spacing:-4px;line-height:1.05') +
      '<div style="position:absolute;left:142px;width:620px;top:228px;height:8px;border-radius:4px;background:#2A2B30"><i style="display:block;width:60%;height:100%;border-radius:4px;background:var(--fill)"></i></div>' +
      abs(0, 252, '7:30 total', 'width:904px;text-align:center;font-size:19px;color:var(--text-3)');
    return hdr('Timer') + panel(28, 76, 904, 332, h) + '<div class="btn l">Cancel</div><div class="btn r primary">Pause</div>' + nav() + SAMPLE; } };

  // Approved 2026-11-29 (P-10): set any duration. Same wheel as the alarm editor.
  S['timer-set'] = { bg: 'full', title: 'Timer, set a duration', html: function () {
    function col(prev, cur, next, unit) {
      return '<div class="row" style="gap:10px;align-items:center"><div style="text-align:center;width:84px"><div class="c3" style="font-size:30px;height:64px;line-height:64px">' + prev + '</div>' +
        '<div style="font-size:54px;height:76px;line-height:76px">' + cur + '</div><div class="c3" style="font-size:30px;height:64px;line-height:64px">' + next + '</div></div>' +
        '<div class="c3" style="font-size:20px;width:40px">' + unit + '</div></div>';
    }
    var wheel = '<div style="position:absolute;left:162px;top:82px;width:580px;height:76px;border-radius:14px;background:rgba(255,255,255,0.07)"></div>' +
      abs(162, 18, '<div class="row" style="justify-content:center;gap:34px;font-weight:500;width:580px">' + col('', '0', '1', 'hr') + col('09', '10', '11', 'min') + col('29', '30', '31', 'sec') + '</div>');
    var presets = '<div class="row" style="position:absolute;left:0;right:0;top:250px;justify-content:center;gap:16px">' +
      ['1 min', '3 min', '5 min', '10 min', '15 min', '30 min'].map(function (m) { return '<div class="btn" style="position:static;width:118px;height:52px;font-size:19px">' + m + '</div>'; }).join('') + '</div>';
    return hdr('Timer') + panel(28, 76, 904, 332, wheel + presets) + '<div class="btn r primary">Start</div>' + nav(); } };

  S.markets = { title: 'Financial Dashboard', html: function () {
    var cols = [['Market Indexes', [['SPX', '6,584', '+0.84%', 1], ['DJI', '46,142', '+0.32%', 1], ['NDX', '24,218', '+1.12%', 1], ['RUT', '2,408', '−0.24%', 0], ['VIX', '16.82', '−2.15%', 0]]],
                ['Crypto', [['BTC', '94,218', '+2.41%', 1], ['ETH', '3,248', '+1.82%', 1], ['SOL', '158.42', '+3.24%', 1], ['XRP', '2.18', '−0.82%', 0], ['ADA', '0.64', '+1.45%', 1]]],
                ['Stocks', [['NVDA', '182.42', '+1.64%', 1], ['AMZN', '224.18', '+0.72%', 1], ['GOOGL', '198.62', '−0.35%', 0], ['SOFI', '28.42', '+2.18%', 1], ['BAC', '48.62', '−0.21%', 0]]]];
    var h = '';
    cols.forEach(function (c, ci) {
      var x = 24 + ci * 292;
      if (ci) h += '<div style="position:absolute;left:' + (x - 12) + 'px;top:22px;width:1px;height:264px;background:rgba(255,255,255,0.16)"></div>';
      h += abs(x, 20, c[0], 'font-size:20px;font-weight:600');
      c[1].forEach(function (r, ri) {
        h += '<div class="row" style="position:absolute;left:' + x + 'px;top:' + (64 + ri * 46) + 'px;width:268px;font-size:19px">' +
          '<span style="width:76px;font-weight:600">' + r[0] + '</span><span class="c2" style="flex:1;text-align:right">' + r[1] + '</span><span class="' + (r[3] ? 'up' : 'dn') + '" style="width:92px;text-align:right">' + r[2] + '</span></div>';
      });
    });
    h += abs(24, 298, 'Market Closed', 'font-size:15px;color:var(--text-3)') + abs(560, 298, 'Last updated 3:41 AM', 'width:320px;text-align:right;font-size:15px;color:var(--text-3)');
    return hdr('Markets') + panel(28, 76, 904, 332, h) + nav() + SAMPLE; } };

  S.weather = { title: 'Weather Dashboard', html: function () {
    var h = abs(26, 20, 'Your City', 'font-size:21px;font-weight:600') +
      abs(24, 52, '<div class="row" style="gap:10px"><span style="font-size:92px;font-weight:500;letter-spacing:-3px;line-height:1">42°</span>' + I('nightCloud', 64, 'c2') + '</div>') +
      abs(26, 152, '<div style="font-size:21px">Partly Cloudy</div><div class="c3" style="font-size:18px;margin-top:4px">H: 49°  L: 35°</div><div class="c2" style="font-size:17px;margin-top:18px">Feels like 38°</div><div class="c2" style="font-size:17px;margin-top:4px">Humidity 68% · Wind 7 mph</div>') +
      '<div style="position:absolute;left:330px;top:22px;width:1px;height:264px;background:rgba(255,255,255,0.12)"></div>' + abs(360, 20, '5-Day Forecast', 'font-size:21px;font-weight:600');
    [['Fri', 'sun', '48°', '34°'], ['Sat', 'cloud', '51°', '37°'], ['Sun', 'rain', '46°', '32°'], ['Mon', 'sun', '44°', '30°'], ['Tue', 'partly', '47°', '33°']].forEach(function (d, i) {
      var c = d[1] === 'sun' ? '#CDB98E' : 'var(--text-2)';
      h += abs(360 + i * 104, 80, '<div class="c2" style="font-size:19px">' + d[0] + '</div><div style="margin:14px 0">' + I(d[1], 42, '', c) + '</div><div style="font-size:24px;font-weight:600">' + d[2] + '</div><div class="c3" style="font-size:19px;margin-top:4px">' + d[3] + '</div>', 'width:104px;text-align:center');
    });
    h += abs(360, 298, 'Weather data by Open-Meteo.com', 'font-size:15px;color:var(--text-3)') + abs(640, 298, 'Last updated 3:40 AM', 'width:240px;text-align:right;font-size:15px;color:var(--text-3)');
    return hdr('Weather') + panel(28, 76, 904, 332, h) + nav() + SAMPLE; } };

  S.settings = { title: 'Android Settings theme (proposed)', html: function () {
    var rows = [['wifi', 'Network & Internet', 'Wi-Fi, hotspot'], ['bluetooth', 'Connected Devices', 'Bluetooth, pairing'], ['apps', 'Apps & Notifications', 'Permissions, default apps'], ['sun', 'Display', 'Brightness, appearance']];
    var h = rows.map(function (r, i) {
      return '<div class="row" style="height:66px;padding:0 24px;gap:20px;' + (i ? 'border-top:1px solid var(--line)' : '') + '">' + I(r[0], 30, 'c2') +
        '<div style="flex:1"><div style="font-size:21px;font-weight:500">' + r[1] + '</div><div class="c3" style="font-size:16px;margin-top:2px">' + r[2] + '</div></div>' + I('chev', 20, 'c3') + '</div>';
    }).join('');
    return hdr('Settings') + '<div class="field" style="left:28px;top:76px;width:904px;height:54px">' + I('search', 24, 'c3') + '<span class="c3">Search settings</span></div>' +
      panel(28, 140, 904, 266, h) + nav() + mark('Proposed theme · native settings unchanged', 1); } };

  S['launcher-settings'] = { bg: 'full', title: 'Launcher Settings (proposed)', html: function () {
    var sec = [['palette', 'Appearance', 1], ['home', 'Home & Ticker'], ['cloud', 'Weather'], ['bulb', 'Smart Home'], ['mic', 'Voice Assistant'], ['eyeOff', 'Hidden Apps']];
    var l = sec.map(function (s, i) {
      return '<div class="row" style="height:46px;margin:0 10px;padding:0 14px;gap:14px;border-radius:12px;font-size:19px;' + (s[2] ? 'background:rgba(98,109,123,0.55)' : '') + '">' + I(s[0], 22, '', s[2] ? 'var(--text)' : 'var(--text-2)') + '<span' + (s[2] ? '' : ' class="c2"') + '>' + s[1] + '</span></div>';
    }).join('');
    function srow(y, label, ctl, first) { return '<div class="row" style="position:absolute;left:26px;right:26px;top:' + y + 'px;height:64px;gap:18px;' + (first ? '' : 'border-top:1px solid var(--line);') + 'font-size:20px">' + label + ctl + '</div>'; }
    var r = '<div style="position:absolute;left:26px;top:16px;font-size:13px;font-weight:700;letter-spacing:2.4px;color:var(--text-3)">APP ICONS</div>' +
      srow(36, '<span style="width:120px">Brightness</span>', slider(80) + '<span class="c2" style="width:48px;text-align:right">80%</span>', 1) +
      srow(100, '<span style="width:120px">Saturation</span>', slider(85) + '<span class="c2" style="width:48px;text-align:right">85%</span>') +
      srow(164, '<span style="flex:1">24-hour clock</span>', sw(0)) + srow(228, '<span style="flex:1">Automatic Night Mode</span>', sw(1));
    return hdr('Launcher') + panel(28, 76, 268, 332, '<div style="padding-top:12px">' + l + '</div>') + panel(312, 76, 620, 332, r) + nav() + mark('Proposed · not in references', 1); } };

  S['hidden-apps'] = { bg: 'full', title: 'Hidden Apps', html: function () {
    var a = [APPS[0], APPS[1], APPS[5]];
    var h = a.map(function (x, i) {
      return '<div class="row" style="height:84px;padding:0 24px;gap:22px;' + (i ? 'border-top:1px solid var(--line)' : '') + '">' +
        '<div style="width:52px;height:52px;border-radius:14px;background:' + x[1] + ';filter:brightness(.8) saturate(.85);display:flex;align-items:center;justify-content:center">' + I(x[2], 28, '', '#EDEDF0') + '</div>' +
        '<span style="flex:1;font-size:22px">' + x[0] + '</span><div style="height:44px;padding:0 22px;border-radius:12px;background:var(--raised);display:flex;align-items:center;font-size:19px">Unhide</div></div>';
    }).join('');
    return hdr('Hidden Apps') + panel(28, 76, 904, 254, h) + nav() + mark('Sample apps · placeholder icons'); } };

  // ---------- notifications ----------
  S['notif-banner'] = { title: 'Notification banner', html: function () {
    return homeBase() + '<div style="position:absolute;left:210px;top:20px;width:540px;height:112px;border-radius:22px;background:rgba(60,61,67,0.97);border:1px solid rgba(255,255,255,0.09);box-shadow:0 12px 36px rgba(0,0,0,0.5);z-index:5">' +
      '<div style="position:absolute;left:24px;top:22px;width:68px;height:68px;border-radius:16px;background:#4A4B51;display:flex;align-items:center;justify-content:center">' + I('clock', 36, 'c2') + '</div>' +
      abs(112, 18, '<div class="c3" style="font-size:14px;font-weight:600;letter-spacing:1.6px">CLOCK · NOW</div><div style="font-size:23px;font-weight:600;margin-top:4px">Timer complete</div><div class="c2" style="font-size:19px;margin-top:2px">Kitchen Timer</div>') +
      abs(496, 18, I('x', 24, 'c2')) + '</div>' + SAMPLE; } };
  function ncard(y, ic, app, title, body, when) {
    return '<div style="position:absolute;left:28px;top:' + y + 'px;width:904px;height:136px;border-radius:24px;background:var(--panel);border:1px solid var(--panel-edge)">' +
      '<div style="position:absolute;left:28px;top:24px;width:88px;height:88px;border-radius:20px;background:#4A4B51;display:flex;align-items:center;justify-content:center">' + I(ic, 44, 'c2') + '</div>' +
      abs(144, 24, '<div class="c3" style="font-size:15px;font-weight:600;letter-spacing:1.8px">' + app + '</div><div style="font-size:28px;font-weight:600;margin-top:6px">' + title + '</div><div class="c2" style="font-size:21px;margin-top:4px">' + body + '</div>') +
      abs(640, 24, when, 'width:236px;text-align:right;font-size:17px;color:var(--text-3)') + '</div>';
  }
  S['notif-center'] = { title: 'Notification center', html: function () {
    return hdr('Notifications') + ncard(76, 'clock', 'CLOCK', 'Timer complete', 'Kitchen Timer', 'Now') + ncard(228, 'calendar', 'CALENDAR', 'Upcoming event', 'Dinner at 6:00 PM', '12 min ago') +
      nav() + '<div class="btn r">Clear All</div>' + SAMPLE; } };
  function emptyState(ic, t, p) { return '<div class="empty"><div class="ec">' + I(ic, 50) + '</div><h3>' + t + '</h3><p>' + p + '</p></div>'; }
  S['notif-empty'] = { title: 'Notifications: empty', html: function () { return hdr('Notifications') + emptyState('bell', 'No notifications', 'You’re all caught up.') + nav(); } };

  // ---------- multitask ----------
  S.multitask = { title: 'Recent apps', html: function () {
    var center = '<div style="position:absolute;left:256px;top:128px;width:448px;height:224px;border-radius:22px;background:#2F3035;border:2px solid rgba(220,220,226,0.45);overflow:hidden">' +
      '<div style="position:absolute;left:24px;top:24px;width:176px;height:176px;border-radius:14px;background:#55565C;display:flex;align-items:center;justify-content:center">' + I('disc', 96, '', '#2F3035') + '</div>' +
      abs(226, 34, '<div style="font-size:22px;font-weight:600">Now Playing</div><div class="c3" style="font-size:16px;margin-top:4px">Music library</div><div style="margin-top:20px;width:190px">' + slider(45).replace('<b', '<b style="display:none"') + '</div><div class="row" style="gap:34px;margin-top:26px">' + I('prev', 30) + I('pause', 34) + I('next', 30) + '</div>') + '</div>';
    var left = '<div style="position:absolute;left:-140px;top:128px;width:364px;height:224px;border-radius:22px;background:#2A2B30;opacity:.5;overflow:hidden">' +
      [0, 1, 2, 3].map(function (i) { return '<div style="position:absolute;left:156px;top:' + (26 + i * 48) + 'px;width:180px;height:36px;border-radius:8px;background:#3A3B41"></div>'; }).join('') + '</div>';
    var right = '<div style="position:absolute;left:736px;top:128px;width:364px;height:224px;border-radius:22px;background:#2A2B30;opacity:.5;overflow:hidden">' +
      abs(24, 50, '04:32', 'font-size:64px;font-weight:500;color:var(--text-2)') + '</div>';
    var labels = abs(40, 88, '<div class="row" style="gap:10px;opacity:.55">' + I('gear', 26, 'c2') + '<span style="font-size:20px">Settings</span></div>') +
      abs(256, 88, '<div class="row" style="gap:10px">' + I('music', 26) + '<span style="font-size:21px;font-weight:500">Music</span></div>') +
      abs(752, 88, '<div class="row" style="gap:10px;opacity:.55">' + I('clock', 26, 'c2') + '<span style="font-size:20px">Clock</span></div>');
    var dots = '<div class="row" style="position:absolute;left:0;right:0;top:384px;justify-content:center;gap:10px"><i style="width:7px;height:7px;border-radius:50%;background:#55565C"></i><i style="width:7px;height:7px;border-radius:50%;background:var(--text-2)"></i><i style="width:7px;height:7px;border-radius:50%;background:#55565C"></i></div>';
    return hdr('Recent Apps') + left + right + center + labels + dots + nav(2) + '<div class="btn r">Clear All</div>' + SAMPLE; } };
  S['multitask-empty'] = { title: 'Recent apps: empty', html: function () { return hdr('Recent Apps') + emptyState('layers', 'No recent apps', 'Recently opened apps will appear here.') + nav(2); } };

  // ---------- overlays ----------
  S.power = { title: 'Power menu', html: function () {
    var b = [['moon', 'Sleep', 268], ['restart', 'Restart', 480], ['power', 'Shut Down', 692]].map(function (x) {
      return '<div style="position:absolute;left:' + (x[2] - 60) + 'px;top:186px;width:120px;height:120px;border-radius:50%;background:#4A4B51;display:flex;align-items:center;justify-content:center;z-index:6">' + I(x[0], 50) + '</div>' +
        abs(x[2] - 100, 322, x[1], 'width:200px;text-align:center;font-size:22px;z-index:6');
    }).join('');
    return homeBase() + '<div class="scrim"></div><div class="dialog" style="left:134px;top:82px;width:692px;height:316px"></div>' +
      abs(0, 112, '<span class="heading" style="color:var(--text)">Power</span>', 'width:960px;text-align:center;z-index:6') + abs(770, 104, I('x', 28, 'c2'), 'z-index:6') + b; } };
  S.volume = { title: 'Volume overlay', html: function () {
    return homeBase({ noTicker: true }) + '<div class="row" style="position:absolute;left:230px;top:376px;width:500px;height:76px;border-radius:24px;background:rgba(58,59,65,0.97);border:1px solid var(--panel-edge);box-shadow:0 8px 24px rgba(0,0,0,0.45);z-index:5;padding:0 26px;gap:20px">' +
      I('speaker', 32, 'c2') + slider(60) + '<span style="font-size:20px;width:50px;text-align:right">60%</span></div>'; } };

  function dlg(bg, ic, icColor, title, body, a, b, danger, errTint) {
    return bg + '<div class="scrim"></div><div class="dialog" style="left:174px;top:92px;width:612px;height:296px;padding-top:26px">' +
      '<div class="di"' + (danger || errTint ? ' style="background:rgba(117,76,82,0.5)"' : '') + '>' + I(ic, 32, '', icColor) + '</div><h2>' + title + '</h2><p>' + body + '</p>' +
      '<div class="btn" style="left:32px;top:212px;width:264px">' + a + '</div><div class="btn ' + (danger ? 'danger' : 'primary') + '" style="left:316px;top:212px;width:264px">' + b + '</div></div>';
  }
  var BLUR_LIST = hdr('Applications', false) + panel(28, 76, 904, 120, '') + panel(28, 210, 904, 120, '');
  S['dialog-confirm'] = { title: 'Confirmation dialog', html: function () { return dlg(homeBase(), 'restart', 'var(--text)', 'Restart device?', 'Your Echo Show will restart.<br>Any unsaved changes may be lost.', 'Cancel', 'Restart'); } };
  S['dialog-destructive'] = { title: 'Destructive dialog', html: function () { return dlg(BLUR_LIST, 'trash', '#E2B3B9', 'Uninstall application?', 'This application and its local data<br>will be removed from your device.', 'Cancel', 'Uninstall', 1); } };
  S['dialog-install'] = { title: 'Installation dialog', html: function () { return dlg(hdr('Downloads', false) + panel(28, 76, 904, 300, ''), 'download', 'var(--text)', 'Install application?', 'Do you want to install Voice Recorder?', 'Cancel', 'Install'); } };
  S['dialog-error'] = { title: 'Error dialog', html: function () {
    return dlg(homeBase(), 'alertCircle', '#D4A0A5', 'Connection unavailable', 'Unable to connect to the network.<br>Check your connection and try again.', 'Dismiss', 'Try Again', 0, 1); } };
  S['dialog-permission'] = { title: 'Permission dialog', html: function () {
    var c = [['While using the app', 1], ['Only this time'], ['Don’t allow']].map(function (x, i) {
      return '<div class="btn' + (x[1] ? ' primary' : '') + '" style="left:32px;top:' + (192 + i * 64) + 'px;width:548px;height:52px;font-size:20px">' + x[0] + '</div>';
    }).join('');
    return BLUR_LIST + '<div class="scrim"></div><div class="dialog" style="left:174px;top:44px;width:612px;height:392px;padding-top:24px"><div class="di">' + I('mic', 32) + '</div><h2>Allow microphone access?</h2><p>Voice Recorder wants to use your microphone.</p>' + c + '</div>'; } };

  // ---------- keyboard ----------
  function kb(rows3, bottomAction, opts) {
    opts = opts || {};
    var h = '<div style="position:absolute;left:12px;top:160px;width:936px;height:308px;border-radius:20px;background:rgba(30,31,35,0.92);border:1px solid var(--panel-edge)"></div>';
    function k(x, y, w, label, cls) { return '<div class="key ' + (cls || '') + '" style="left:' + x + 'px;top:' + y + 'px;width:' + w + 'px">' + label + '</div>'; }
    rows3[0].forEach(function (c, i) { h += k(26 + i * 91.2, 178, 84, c, opts.sel === c ? 'act' : ''); });
    rows3[1].forEach(function (c, i) { h += k((rows3[1].length === 9 ? 71.6 : 26) + i * 91.2, 248, 84, c); });
    h += k(26, 318, 122, opts.shiftLabel || I('shift', 26, 'c2'), 'mod');
    rows3[2].forEach(function (c, i) { h += k(162.8 + i * 91.2, 318, 84, c); });
    h += k(812, 318, 122, I('backspace', 30, 'c2'), 'mod');
    h += k(26, 388, 116, opts.modeLabel || '?123', 'mod') + k(152, 388, 68, ',', 'mod') + k(230, 388, 476, '<span class="c3" style="font-size:18px">English</span>') + k(716, 388, 68, '.', 'mod') + k(794, 388, 140, bottomAction, 'act');
    return h;
  }
  var QW = [['Q', 'W', 'E', 'R', 'T', 'Y', 'U', 'I', 'O', 'P'], ['A', 'S', 'D', 'F', 'G', 'H', 'J', 'K', 'L'], ['Z', 'X', 'C', 'V', 'B', 'N', 'M']];
  function searchField(t) { return '<div class="field focus" style="left:28px;top:76px;width:904px">' + I('search', 24, 'c2') + '<span>' + t + '<span class="caret"></span></span></div>'; }
  S['kb-qwerty'] = { title: 'Keyboard: QWERTY', html: function () { return hdr('Search', '<span class="hdr-time small" style="position:static">3:41</span>') + searchField('Search apps') + kb(QW, I('search', 28)); } };
  S['kb-symbols'] = { title: 'Keyboard: symbols', html: function () {
    return hdr('Search', '<span class="hdr-time small" style="position:static">3:41</span>') + '<div class="field focus" style="left:28px;top:76px;width:904px"><span class="c3">Search apps</span></div>' +
      kb([['1', '2', '3', '4', '5', '6', '7', '8', '9', '0'], ['@', '#', '$', '%', '&amp;', '-', '+', '(', ')'], ['!', '*', '"', '\'', ':', ';', '?']], I('search', 28), { shiftLabel: '1/2', modeLabel: 'ABC' }); } };
  S['kb-symbols2'] = { title: 'Keyboard: symbols page 2', html: function () {
    return hdr('Search', '<span class="hdr-time small" style="position:static">3:41</span>') + '<div class="field focus" style="left:28px;top:76px;width:904px"><span class="c3">Search apps</span></div>' +
      kb([['~', '`', '|', '•', '√', 'π', '÷', '×', '¶', '∆'], ['£', '€', '¥', '^', '°', '=', '{', '}', '\\'], ['©', '®', '™', '_', '[', ']', '/']], I('search', 28), { shiftLabel: '2/2', modeLabel: 'ABC' }) +
      mark('Designed by Claude · page 2 not in references', 1); } };
  S['kb-numeric'] = { title: 'Keyboard: numeric', html: function () {
    var keys = ['1', '2', '3', I('backspace', 30, 'c2'), '4', '5', '6', '−', '7', '8', '9', '+', 'ABC', '0', '.', I('check', 30)];
    var h = '<div style="position:absolute;left:12px;top:160px;width:936px;height:308px;border-radius:20px;background:rgba(30,31,35,0.92);border:1px solid var(--panel-edge)"></div>';
    keys.forEach(function (k, i) {
      var cls = i === 15 ? 'act' : (i % 4 === 3 || i === 12) ? 'mod' : '';
      h += '<div class="key ' + cls + '" style="left:' + (26 + (i % 4) * 229) + 'px;top:' + (178 + Math.floor(i / 4) * 70) + 'px;width:221px">' + k + '</div>';
    });
    return hdr('Input', '<span class="hdr-time small" style="position:static">3:41</span>') + '<div class="field focus" style="left:28px;top:76px;width:904px"><span>125<span class="caret"></span></span></div>' + h; } };
  S['kb-longpress'] = { title: 'Keyboard: long press', html: function () {
    var pop = '<div style="position:absolute;left:168px;top:78px;width:404px;height:84px;border-radius:18px;background:rgba(66,67,73,0.98);border:1px solid rgba(255,255,255,0.1);box-shadow:0 10px 28px rgba(0,0,0,0.5);z-index:6">' +
      ['È', 'É', 'Ê', 'Ë', 'Ē'].map(function (c, i) { return '<div class="key' + (i === 1 ? ' act' : '') + '" style="left:' + (12 + i * 78) + 'px;top:12px;width:70px">' + c + '</div>'; }).join('') + '</div>';
    return hdr('Search', '<span class="hdr-time small" style="position:static">3:41</span>') + '<div class="field focus" style="left:28px;top:76px;width:904px"><span>Caf<span class="caret"></span></span></div>' + kb(QW, I('search', 28), { sel: 'E' }) + pop; } };
  S['text-select'] = { title: 'Text selection', html: function () {
    var h = abs(26, 22, 'Shopping list', 'font-size:26px;font-weight:600') +
      '<div class="row" style="position:absolute;left:22px;top:72px;height:58px;border-radius:14px;background:rgba(66,67,73,0.98);border:1px solid rgba(255,255,255,0.1);box-shadow:0 8px 22px rgba(0,0,0,0.45);font-size:20px">' +
      ['Cut', 'Copy', 'Paste', 'Select All'].map(function (t, i) { return '<div style="padding:0 26px;' + (i ? 'border-left:1px solid var(--line)' : '') + '">' + t + '</div>'; }).join('') + '</div>' +
      abs(26, 150, '<span style="background:rgba(98,109,123,0.85);padding:2px 2px">Coffee beans</span>', 'font-size:23px') +
      '<div style="position:absolute;left:22px;top:178px;width:12px;height:12px;border-radius:50%;background:#DADADF"></div><div style="position:absolute;left:162px;top:178px;width:12px;height:12px;border-radius:50%;background:#DADADF"></div>' +
      abs(26, 196, 'Paper towels', 'font-size:23px') + abs(26, 238, 'Dish soap', 'font-size:23px');
    return hdr('Notes', '<span class="hdr-time small" style="position:static">3:41</span>') + panel(28, 76, 904, 300, h) + nav() + SAMPLE; } };

  // ---------- feedback ----------
  S.loading = { title: 'Loading state', html: function () {
    return hdr('Applications', '<span class="hdr-time small" style="position:static">3:41</span>') +
      '<svg width="84" height="84" viewBox="0 0 84 84" style="position:absolute;left:438px;top:164px"><circle cx="42" cy="42" r="38" stroke="#3A3B41" stroke-width="6" fill="none"/><path d="M42 4a38 38 0 0 1 36 26" stroke="#D8D8DC" stroke-width="6" fill="none" stroke-linecap="round"/></svg>' +
      abs(0, 270, 'Loading applications…', 'width:960px;text-align:center;font-size:26px;color:var(--text-2)') + nav(); } };
  S['toast'] = { title: 'Toast on Home', html: function () { return homeBase({ noTicker: true }) + '<div class="toast">' + I('checkCircle', 30, '', '#A4BCAE') + 'Settings saved</div>'; } };
  S['toast-variants'] = { title: 'Toast variants (component sheet)', html: function () {
    var v = [['Success', 'checkCircle', '#A4BCAE', 'Settings saved', '2 s'], ['Information', 'info', '#BDBDC3', 'Copied to clipboard', '2 s'], ['Warning', 'alertTri', '#C5B28D', 'Connection unstable', '4 s'], ['Error', 'alertCircle', '#D4A0A5', 'Unable to save changes', '4 s']];
    return hdr('Toasts', false) + v.map(function (x, i) {
      return abs(60, 92 + i * 92, '<span style="font-size:22px">' + x[0] + '</span><span class="c3" style="font-size:18px;margin-left:12px">' + x[4] + '</span>', 'width:300px;line-height:72px') +
        '<div class="toast" style="left:560px;top:' + (92 + i * 92) + 'px">' + I(x[1], 30, '', x[2]) + x[3] + '</div>';
    }).join('') + mark('Component sheet'); } };

  // ---------- controls ----------
  S.inputs = { title: 'Text fields and dropdowns', html: function () {
    var l = abs(26, 18, 'Device name', 'font-size:17px;color:var(--text-2)') + '<div class="field focus" style="left:24px;top:46px;width:392px;height:62px"><span>Echo Show<span class="caret"></span></span></div>' +
      abs(26, 130, 'Password', 'font-size:17px;color:var(--text-2)') + '<div class="field" style="left:24px;top:158px;width:392px;height:62px;justify-content:space-between"><span style="letter-spacing:5px">••••••••</span>' + I('eye', 28, 'c2') + '</div>';
    var r = abs(26, 18, 'Time format', 'font-size:17px;color:var(--text-2)') + '<div class="field focus" style="left:24px;top:46px;width:392px;height:62px;justify-content:space-between">12-hour' + I('chevUp', 24, 'c2') + '</div>' +
      '<div style="position:absolute;left:24px;top:118px;width:392px;border-radius:16px;background:rgba(66,67,73,0.98);border:1px solid rgba(255,255,255,0.1);padding:8px;box-shadow:0 10px 26px rgba(0,0,0,0.4)">' +
      '<div class="row" style="height:52px;border-radius:12px;background:var(--select);padding:0 16px;font-size:21px;justify-content:space-between">12-hour' + I('check', 24) + '</div>' +
      '<div class="row" style="height:52px;padding:0 16px;font-size:21px" class="c2">24-hour</div></div>';
    return hdr('Input Controls', '<span class="hdr-time small" style="position:static">3:41</span>') + panel(28, 76, 440, 300, l) + panel(492, 76, 440, 300, r) + nav(); } };
  S.selection = { title: 'Switches, checkboxes, radios', html: function () {
    function lab(t, y) { return abs(26, y, t, 'font-size:13px;font-weight:700;letter-spacing:2.4px;color:var(--text-3)'); }
    function srow(y, t, on, first) { return '<div class="row" style="position:absolute;left:26px;right:26px;top:' + y + 'px;height:72px;font-size:22px;justify-content:space-between;' + (first ? '' : 'border-top:1px solid var(--line)') + '">' + t + sw(on) + '</div>'; }
    var l = lab('SWITCHES', 18) + srow(42, 'Wi-Fi', 1, 1) + srow(114, 'Bluetooth', 0) + srow(186, 'Night Mode', 1);
    function cb(y, t, on) { return '<div class="row" style="position:absolute;left:26px;top:' + y + 'px;gap:16px;font-size:21px"><div style="width:30px;height:30px;border-radius:8px;' + (on ? 'background:var(--select)' : 'border:2px solid #6A6A70') + ';display:flex;align-items:center;justify-content:center">' + (on ? I('check', 22) : '') + '</div>' + t + '</div>'; }
    function rb(x, t, on) { return '<div class="row" style="position:absolute;left:' + x + 'px;top:224px;gap:14px;font-size:21px"><div style="width:30px;height:30px;border-radius:50%;border:2px solid ' + (on ? '#D8D8DC' : '#6A6A70') + ';display:flex;align-items:center;justify-content:center">' + (on ? '<i style="width:16px;height:16px;border-radius:50%;background:#D8D8DC"></i>' : '') + '</div>' + t + '</div>'; }
    var r = lab('CHECKBOXES', 18) + cb(52, 'Show weather', 1) + cb(104, 'Show date', 0) + '<div class="div-h" style="position:absolute;left:26px;right:26px;top:156px"></div>' + lab('RADIO BUTTONS', 176) + rb(26, 'Automatic', 1) + rb(214, 'Manual', 0);
    return hdr('Selection Controls', '<span class="hdr-time small" style="position:static">3:41</span>') + panel(28, 76, 440, 300, l) + panel(492, 76, 440, 300, r) + nav(); } };
  S.sliders = { title: 'Sliders', html: function () {
    function srow(y, ic, t, p, first) {
      return '<div style="position:absolute;left:26px;right:26px;top:' + y + 'px;height:92px;' + (first ? '' : 'border-top:1px solid var(--line)') + '">' + abs(0, 26, I(ic, 34, 'c2')) +
        abs(62, 16, t, 'font-size:20px') + abs(700, 16, p + '%', 'width:150px;text-align:right;font-size:20px;color:var(--text-2)') + '<div class="row" style="position:absolute;left:62px;right:0;top:54px">' + slider(p) + '</div></div>';
    }
    return hdr('Adjustment Controls', '<span class="hdr-time small" style="position:static">3:41</span>') + panel(28, 76, 904, 300, srow(10, 'sun', 'Brightness', 75, 1) + srow(102, 'speaker', 'Media volume', 50) + srow(194, 'alarm', 'Alarm volume', 85)) + nav(); } };

  window.SB_SCREENS = S;
  var id = new URLSearchParams(location.search).get('s') || 'home';
  var s = S[id] || S.home;
  document.title = 'Space Black · ' + s.title;
  var bg = document.querySelector('.screen');
  if (s.bg === 'aod' || s.bg === 'night' || s.bg === 'full') bg.className = 'screen ' + s.bg;
  document.querySelector('.layer').innerHTML = s.html();
})();
