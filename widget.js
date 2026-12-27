// Eigene Gewohnheiten hier eintragen (die id bleibt, der Name kann sich ändern)
const HABITS = [
  { id: "move", name: "Bewegung" },
  { id: "read", name: "Lesen" },
  { id: "me", name: "Etwas nur für mich getan" },
  { id: "sleep", name: "Früh ins Bett gehen" },
];
const GOAL = 8;
const BACK = 30; // so viele Tage kann man zurückblättern
const STAY = 10 * 60000; // danach springt die Ansicht von selbst auf heute

const M = Modifier, P = ColorProvider, middle = Alignment.CenterVertically;
// helleres Rauchgrau, in hellem und dunklem Modus gleich
const K = { ground: "#3A404B", ink: "#F7F9FB", soft: "#CDD4DE", line: "#A3ADBD", track: "#59616F", accent: "#4FD0F8", onAccent: "#06222E", green: "#4BE592", onGreen: "#072416" };
// jede Gewohnheit hat ihre Farbe
const TINTS = ["#FF9E7D", "#C3A4FF", "#FFD95F", "#6FCFFA", "#F8A5C2", "#97D39A"];

const DAY = 86400000;
const dayAt = (year, month, day) => Date.UTC(year, month - 1, day) / DAY;
const FORMATS = new Map(), formatOf = (locale, options) => { const key = locale + JSON.stringify(options); if (!FORMATS.has(key)) FORMATS.set(key, new Intl.DateTimeFormat(locale, options)); return FORMATS.get(key); };
const dayOf = (when, zone) => {
  const date = new Date(when), p = {};
  for (const { type, value } of formatOf("en-US", { timeZone: zone, year: "numeric", month: "numeric", day: "numeric" }).formatToParts(date)) p[type] = +value;
  return dayAt(p.year, p.month, p.day);
};
const streak = (markOf, today) => { let n = 0; for (let day = markOf(today) ? today : today - 1; markOf(day) && n < 3660; day--) n++; return n; };
const midnights = (now, n = 3) => Array.from({ length: n }, (_, i) => { const d = new Date(now); return { at: new Date(d.getFullYear(), d.getMonth(), d.getDate() + i + 1).getTime() + 1000, state: {} }; });

const todayOf = ctx => dayOf(ctx.now, ctx.timeZone);
// der aufgeschlagene Tag: heute, oder für STAY ein früherer
const shownOf = ctx => { const v = ctx.state.view, t = todayOf(ctx); return v && ctx.now < v.until && v.day < t && v.day >= t - BACK ? v.day : t; };
const on = (ctx, args) => { const d = shownOf(ctx); return d === todayOf(ctx) ? { ...args } : { ...args, day: d }; };
const entry = (s, d) => s.log[d] ?? { done: [], water: 0 };
const ticks = (s, d) => HABITS.filter(h => entry(s, d).done.includes(h.id)).length;
// Voller Tag: alle Gläser Wasser und höchstens eine Gewohnheit offen
const full = (s, d) => ticks(s, d) >= HABITS.length - 1 && entry(s, d).water >= GOAL;
const shareOf = (s, d) => (full(s, d) ? 1 : (ticks(s, d) + Math.min(entry(s, d).water, GOAL) / GOAL) / (HABITS.length + 1));

// Gesundheit des Buddys: die letzten 3 Tage, der heutige Einsatz hebt sie an
const health = (s, today) => {
  const past = [1, 2, 3].map(i => today - i).filter(d => s.since != null && d >= s.since);
  const base = past.length ? past.reduce((a, d) => a + shareOf(s, d), 0) / past.length : 0.65;
  return base + (1 - base) * shareOf(s, today);
};
const moodOf = h => (h >= 0.85 ? "top" : h >= 0.6 ? "good" : h >= 0.35 ? "tired" : "sick");
const MOODS = { top: "#4BE592", good: "#FFA48E", tired: "#EDBBD8", sick: "#C4E4B0" };
const WORD = { top: "Topfit", good: "Munter", tired: "Schlapp", sick: "Krank" };

const oval = (cx, cy, rx, ry, color, more) => d => d.drawOval({ color, topLeft: Offset(cx - rx, cy - ry), size: Size(2 * rx, 2 * ry), ...more });
const curve = (path, color, width = 3.5) => d => d.drawPath({ path: Path(path), color, style: Stroke({ width, cap: StrokeCap.Round }) });
const form = (path, color) => d => d.drawPath({ path: Path(path), color });
const bubble = (x, y, r) => [oval(x, y, r, r, K.accent, { style: Stroke({ width: 1.8 }) }), oval(x - r * 0.35, y - r * 0.35, r * 0.25, r * 0.25, K.accent)];
// beat wechselt bei jedem Tipp: der Oktopus schlägt die Arme anders
const octopus = (mood, m, beat = 0) => {
  const skin = { top: "#FF6B5A", good: "#FF7F66", tired: "#C98AB0", sick: "#9DC48A" }[mood], dark = "#2A0F14", white = "#FFFFFF", fit = mood === "top" || mood === "good";
  const arms = !fit ? ["M24 58Q14 76 9 93", "M37 66Q31 80 33 94", "M50 68Q52 82 49 95", "M63 66Q69 80 67 94", "M76 58Q86 76 91 93"]
    : beat ? ["M24 58Q6 62 6 46Q7 38 14 42", "M37 66Q30 92 17 90Q11 87 15 81", "M50 68Q48 86 40 93Q34 97 33 89", "M63 66Q70 92 83 90Q89 87 85 81", "M76 58Q90 80 96 70Q98 62 91 63"]
    : ["M24 58Q10 80 4 70Q2 62 9 63", "M37 66Q34 92 46 93Q53 91 49 85", "M50 68Q52 86 60 93Q66 97 67 89", "M63 66Q66 92 54 93", "M76 58Q94 62 94 46Q93 38 86 42"];
  const suckers = arms.map(a => { const v = a.match(/-?\d+/g).map(Number); return [oval(v[2], v[3], 2, 2, "#FFD3C9"), oval((v[0] + v[2]) / 2, (v[1] + v[3]) / 2, 1.6, 1.6, "#FFD3C9")]; });
  const eyes = mood === "top" ? [curve("M29 43Q36 33 43 43", dark, 4), curve("M57 43Q64 33 71 43", dark, 4)]
    : mood === "good" ? [oval(37, 40, 8.5, 10, white), oval(63, 40, 8.5, 10, white), oval(38.5, 42, 5, 6, dark), oval(61.5, 42, 5, 6, dark), oval(40, 39, 2, 2, white), oval(63, 39, 2, 2, white)]
    : mood === "tired" ? [curve("M30 42L43 42", dark), curve("M57 42L70 42", dark)]
    : [curve("M32 37L42 46M42 37L32 46", dark), curve("M58 37L68 46M68 37L58 46", dark)];
  const mouth = mood === "top" ? [form("M39 51L61 51Q61 66 50 66Q39 66 39 51Z", dark), oval(50, 62, 6, 3, "#FF8A9A")] : curve(mood === "good" ? "M42 53Q50 62 58 53" : mood === "tired" ? "M45 57L55 57" : "M43 60Q50 53 57 60", dark);
  const parts = [arms.map(a => curve(a, skin, 10)), suckers, oval(50, 39, 37, 36, skin), oval(34, 17, 11, 6, white, { alpha: 0.4 }), oval(50, 9, 3, 2, white, { alpha: 0.4 }), eyes, mouth,
    fit ? [oval(25, 52, 6.5, 4.5, "#FFB3C1"), oval(75, 52, 6.5, 4.5, "#FFB3C1")] : null,
    mood === "sick" ? [curve("M62 56L86 70", white, 7), oval(87, 71, 5, 5, "#D63A2F")] : [bubble(9, beat ? 14 : 22, 5), bubble(91, beat ? 22 : 12, 4)],
    mood === "top" ? [bubble(92, 88, 3), bubble(8, 86, 3.5)] : null].flat(3).filter(Boolean);
  return Canvas(m.aspectRatio(1).semantics({ contentDescription: "Buddy: " + WORD[mood] }), { viewport: [100, 100] }, d => parts.forEach(p => p(d)));
};

// Meeresboden mit Algen entlang der Unterkante
const seabed = () => Canvas(M.fillMaxWidth().height(10), d => {
  for (let x = 0; x < 900; x += 46) {
    d.drawPath({ path: Path("M" + x + " 10Q" + (x + 12) + " 2 " + (x + 23) + " 6Q" + (x + 35) + " 10 " + (x + 46) + " 5L" + (x + 46) + " 10Z"), color: "#5A5078" });
    d.drawPath({ path: Path("M" + (x + 30) + " 10Q" + (x + 26) + " 5 " + (x + 31) + " 0"), color: "#2FA66A", style: Stroke({ width: 3, cap: StrokeCap.Round }) });
  }
});

const say = (text, size, weight, color, m = M, more) => Text(String(text), m, { fontSize: size, fontWeight: weight, color, letterSpacing: 0, maxLines: 1, overflow: TextOverflow.Ellipsis, ...more });
const days = n => n + (n === 1 ? " Tag" : " Tage");
const tick = (done, tint) => Box(done ? M.size(22).background(tint, CircleShape) : M.size(22).border(2.5, tint, CircleShape), { contentAlignment: Alignment.Center }, done ? Icon("check", M.size(14), { tint: K.onGreen, bold: true }) : null);

// Blättern: zwei Pfeile um den Tag, bei wenig Platz ein Knopf, der zwischen heute und gestern wechselt
const DAYS = ["Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag"];
const weekday = d => (new Date(d * DAY).getUTCDay() + 6) % 7;
const dayName = (ctx, short) => {
  const d = shownOf(ctx), ago = todayOf(ctx) - d, date = new Date(d * DAY);
  return ago === 0 ? "Heute" : ago === 1 ? "Gestern" : DAYS[weekday(d)].slice(0, 2) + (short ? " " + date.getUTCDate() + "." : ", " + date.getUTCDate() + "." + (date.getUTCMonth() + 1) + ".");
};
const arrow = (icon, to, text, show) => IconButton(show ? M.size(32) : M.size(32).alpha(0), { onClick: action("go", { to }), enabled: show }, Icon(icon, M.size(20), { tint: K.ink, bold: true, contentDescription: text }));
const jump = ctx => {
  const t = todayOf(ctx), past = shownOf(ctx) < t;
  return FilledIconButton(M.size(32), { onClick: action("go", { to: past ? t : t - 1 }), colors: IconButtonDefaults.filledIconButtonColors({ containerColor: past ? K.accent : K.track, contentColor: past ? K.onAccent : K.ink }) },
    Icon(past ? "caretRight" : "caretLeft", M.size(20), { bold: true, contentDescription: past ? "Zurück zu heute" : "Gestern öffnen" }));
};
const pill = (ctx, m) => {
  const t = todayOf(ctx), past = shownOf(ctx) < t;
  return Box(m.height(32).background(past ? K.accent : K.track, CircleShape).clickable(action("go", { to: past ? t : t - 1 })), { contentAlignment: Alignment.Center },
    Row({ verticalAlignment: middle }, past ? null : Icon("caretLeft", M.size(14), { tint: K.ink, bold: true }), say(dayName(ctx, true), 13, FontWeight.Bold, past ? K.onAccent : K.ink)));
};
const nav = (ctx, m, room) => {
  const t = todayOf(ctx), d = shownOf(ctx);
  return room < 130 ? pill(ctx, m) : Row(m, { verticalAlignment: middle },
    arrow("caretLeft", d - 1, "Einen Tag zurück", d > t - BACK), say(dayName(ctx), 15, FontWeight.Bold, d < t ? K.accent : K.ink, M.weight(1), { textAlign: TextAlign.Center }), arrow("caretRight", d + 1, "Einen Tag vor", d < t));
};

const habitRow = (ctx, h, m, lines = ctx.width < 160 || (ctx.width < 300 && ctx.size === "wide") ? 3 : 2) => {
  const done = entry(ctx.state, shownOf(ctx)).done.includes(h.id), small = ctx.width < 160 || ctx.size === "wide" || (ctx.size === "large" && ctx.width < 300);
  return Row(m.toggleable(done, action("tick", on(ctx, { id: h.id })), { role: Role.Checkbox }), { verticalAlignment: middle, horizontalArrangement: Arrangement.spacedBy(small ? 6 : 8) },
    tick(done, TINTS[HABITS.indexOf(h) % TINTS.length]), say(h.name, small ? 13 : 15, done ? FontWeight.Normal : FontWeight.SemiBold, done ? K.soft : K.ink, M.weight(1), { maxLines: lines }));
};
const habitList = (ctx, m, k) => LazyColumn(m, items(HABITS, { key: h => h.id }, h => habitRow(ctx, h, M.fillMaxWidth().fillParentMaxHeight(1 / k))));
const habitGrid = (ctx, m) => Column(m, Array.from({ length: Math.ceil(HABITS.length / 2) }, (_, r) => Row(M.fillMaxWidth().weight(1), { verticalAlignment: middle, horizontalArrangement: Arrangement.spacedBy(8) },
  HABITS.slice(2 * r, 2 * r + 2).map(h => habitRow(ctx, h, M.weight(1).fillMaxHeight())), HABITS.length < 2 * r + 2 ? Spacer(M.weight(1)) : null)));

const waterCount = (n, size) => say(n + "/" + GOAL, size, FontWeight.Bold, n >= GOAL ? K.green : K.ink, M, { fontFeatureSettings: "tnum" });
const minus = (ctx, n) => FilledIconButton(M.size(32), { onClick: action("removeWater", on(ctx)), enabled: n > 0, colors: IconButtonDefaults.filledIconButtonColors({ containerColor: K.track, contentColor: K.ink }) }, Icon("minus", M.size(20), { contentDescription: "Ein Glas weniger" }));
const plus = ctx => FilledIconButton(M.size(32), { onClick: action("addWater", on(ctx)), colors: IconButtonDefaults.filledIconButtonColors({ containerColor: K.accent, contentColor: K.onAccent }) }, Icon("add", M.size(20), { bold: true, contentDescription: "Ein Glas Wasser" }));
const glass = (n, m) => Canvas(m.semantics({ contentDescription: "Glas: " + n + " von " + GOAL }), { viewport: [40, 52] }, d => {
  const level = Math.min(n, GOAL) / GOAL, y = 47 - 40 * level, inset = 4 + 5 * (y - 3) / 46, wave = n % 2 ? 3.5 : -3.5, third = (40 - 2 * inset) / 4;
  d.drawPath({ path: Path("M4 3L36 3L31 49L9 49Z"), color: "#252B35" });
  if (level > 0) {
    d.drawPath({ path: Path("M" + inset + " " + y + "Q" + (inset + third) + " " + (y - wave) + " 20 " + y + "Q" + (40 - inset - third) + " " + (y + wave) + " " + (40 - inset) + " " + y + "L31 49L9 49Z"), color: "#1E9BE0" });
    d.drawPath({ path: Path("M" + (8 + inset / 4) + " 40L32 40L31 49L9 49Z"), color: "#1579C0" });
    [[17, 43, 2.4], [25, 34, 1.7], [15, 26, 1.5], [23, 17, 2]].filter(b => b[1] > y + 4).forEach(([x, by, r]) => d.drawCircle({ color: "#CFF1FF", radius: r, center: Offset(x + (n % 2 ? 2 : 0), by) }));
  }
  d.drawLine({ color: "#FFFFFF", start: Offset(9.5, 9), end: Offset(12, 32), strokeWidth: 2.5, cap: StrokeCap.Round, alpha: 0.55 });
  d.drawPath({ path: Path("M4 3L9 49L31 49L36 3"), color: n >= GOAL ? K.green : K.ink, style: Stroke({ width: 3, cap: StrokeCap.Round }) });
});

const water = (ctx, m, h = 32) => {
  const n = entry(ctx.state, shownOf(ctx)).water, narrow = ctx.width < 160;
  return Row(m, { verticalAlignment: middle }, minus(ctx, n),
    Row(M.weight(1), { verticalAlignment: middle, horizontalArrangement: Arrangement.Center },
      narrow ? Column({ horizontalAlignment: Alignment.CenterHorizontally }, glass(n, M.size(Math.round(Math.min(h, 28) * 0.77), Math.min(h, 28))), waterCount(n, 13))
        : [glass(n, M.size(Math.round(h * 0.77), h)), Spacer(M.width(6)), waterCount(n, ctx.width < 200 && n > 9 ? 15 : 17)]),
    plus(ctx));
};

// Die Woche des aufgeschlagenen Tages, Montag bis Sonntag: ein Kreis füllt sich erst, wenn alles erledigt ist
const week = (ctx, m) => {
  const today = todayOf(ctx), shown = shownOf(ctx), monday = shown - weekday(shown);
  const E = ctx.width < 150 ? 16 : 20, column = (ctx.width - 2 * E) / 7, size = Math.floor(Math.min(30, column - 3));
  return Row(m, DAYS.map((name, i) => {
    const day = monday + i, done = full(ctx.state, day), here = day === shown;
    const circle = done ? M.size(size).background(K.green, CircleShape) : M.size(size).border(2, day > today ? K.track : here && shown < today ? K.accent : K.line, CircleShape);
    return Column(M.weight(1).semantics({ contentDescription: name + (done ? ", voll" : ", offen") + (day === today ? ", heute" : "") + (here && day < today ? ", ausgewählt" : "") }), { horizontalAlignment: Alignment.CenterHorizontally, verticalArrangement: Arrangement.spacedBy(4) },
      Box(circle, { contentAlignment: Alignment.Center }, done && size >= 16 ? Icon("check", M.size(size * 0.6), { tint: K.onGreen, bold: true }) : null),
      say(column < 24 ? name[0] : name.slice(0, 2), 13, here ? FontWeight.Black : FontWeight.Normal, here ? (day < today ? K.accent : K.ink) : K.soft));
  }));
};

// a.day kommt vom gezeigten Tag, ohne Angabe gilt heute
const changeDay = (ctx, a, fn) => {
  const s = ctx.state, t = todayOf(ctx), d = a?.day ?? t;
  s.since ??= t;
  if (d < t) s.view = { day: d, until: ctx.now + STAY };
  s.log[d] = fn(entry(s, d));
  for (const key of Object.keys(s.log)) if (+key < t - 400) delete s.log[key];
};

widget = {
  initialState: { log: {}, since: null, view: null },
  refreshMinutes: 720,
  async load(ctx) { ctx.state.since ??= todayOf(ctx); },
  timeline(ctx) {
    const v = ctx.state.view, back = v && v.until > ctx.now ? [{ at: v.until + 1000, state: {} }] : [];
    return [...back, ...midnights(ctx.now)].sort((a, b) => a.at - b.at);
  },
  actions: {
    go(ctx, a) { ctx.state.view = a.to < todayOf(ctx) ? { day: a.to, until: ctx.now + STAY } : null; },
    tick(ctx, a) { changeDay(ctx, a, e => ({ ...e, done: e.done.includes(a.id) ? e.done.filter(x => x !== a.id) : [...e.done, a.id] })); },
    addWater(ctx, a) { changeDay(ctx, a, e => ({ ...e, water: Math.min(30, e.water + 1) })); },
    removeWater(ctx, a) { changeDay(ctx, a, e => ({ ...e, water: Math.max(0, e.water - 1) })); },
  },
  control: ctx => ({ title: "+1 Glas Wasser", value: entry(ctx.state, todayOf(ctx)).water + " von " + GOAL, icon: "coffeeCup", action: "addWater" }),
  lockScreen: {
    circular: ctx => {
      const s = ctx.state, d = todayOf(ctx), n = ticks(s, d);
      return Box(M.fillMaxSize().padding(2).semantics({ contentDescription: "Heute " + n + " von " + HABITS.length }), { contentAlignment: Alignment.Center },
        CircularProgressIndicator(M.fillMaxSize(), { progress: shareOf(s, d), color: Color.White, trackColor: Color(0x40FFFFFF) }),
        Column(M.padding(10), { horizontalAlignment: Alignment.CenterHorizontally }, Text(n + "/" + HABITS.length, { fontSize: 15, fontWeight: 700, maxLines: 1 }), Text("heute", { fontSize: 11, maxLines: 1 })));
    },
    rectangular: ctx => {
      const s = ctx.state, d = todayOf(ctx);
      return Row(M.fillMaxSize().padding({ start: 18, end: 6 }), { verticalAlignment: middle },
        Column(M.weight(1).padding({ vertical: 8 }), Text("Wasser", { fontSize: 12, maxLines: 1 }), Text(entry(s, d).water + "/" + GOAL, { fontSize: ctx.width < 150 ? 14 : 18, fontWeight: 700, maxLines: 1 })),
        IconButton({ onClick: action("addWater") }, Icon("addCircle", { contentDescription: "Ein Glas Wasser" })));
    },
  },
  render(ctx) {
    const s = ctx.state, W = ctx.width, H = ctx.height, f = ctx.size, today = todayOf(ctx), shown = shownOf(ctx), past = shown < today;
    const E = W < 150 || H < 130 ? 16 : 20, mood = moodOf(health(s, today)), run = streak(d => full(s, d), today);
    const scale = Math.min(ctx.fontScale, 1.2), pitch = W < 160 || (f === "wide" && W < 300) || (f === "large" && W < 300) ? 48 : 40, fits = room => Math.max(1, Math.floor(room / (pitch * scale)));
    const done = ticks(s, shown), status = full(s, shown) ? "Tag voll!" : done + " von " + HABITS.length;
    const series = (size = 17) => say(W < 160 ? days(run) : "Serie " + days(run), size, FontWeight.Bold, K.ink);
    // zeigt beim Zurückblättern den Tag, sonst die Serie
    const dayOr = (text, size = 13) => say(past ? dayName(ctx, true) : text, size, past ? FontWeight.Bold : FontWeight.Normal, past ? K.accent : K.soft);
    const root = kid => Surface({ color: K.ground, contentColor: K.ink }, Column(M.fillMaxSize(), Box(M.weight(1).fillMaxWidth(), kid), H >= 190 ? seabed() : null));

    const n = entry(s, shown).water, beat = (n + done) % 2;
    if (f === "wide") {
      if (H < 160) return root(Row(M.fillMaxSize().padding({ horizontal: E, vertical: 8 }), { verticalAlignment: middle, horizontalArrangement: Arrangement.spacedBy(8) },
        Column(M.width(48).fillMaxHeight(), { horizontalAlignment: Alignment.CenterHorizontally }, octopus(mood, M.weight(1), beat), Row({ verticalAlignment: middle }, glass(n, M.size(12, 16)), waterCount(n, 13)), dayOr(days(run))),
        habitList(ctx, M.weight(1).fillMaxHeight(), fits(H - 16)),
        W >= 265 ? jump(ctx) : null,
        Column({ verticalArrangement: Arrangement.spacedBy(8) }, plus(ctx), W >= 265 ? minus(ctx, n) : jump(ctx))));
      const side = Math.max(108, Math.round(W * 0.37)), low = H < 190;
      return root(Row(M.fillMaxSize().padding({ horizontal: E, vertical: 12 }), { horizontalArrangement: Arrangement.spacedBy(8) },
        Column(M.width(side).fillMaxHeight(),
          Row(M.fillMaxWidth().weight(1), { verticalAlignment: middle, horizontalArrangement: Arrangement.spacedBy(4) }, octopus(mood, M.size(Math.min(side - (low ? 52 : 46), H - 100, 96)), beat),
            low ? Column(M.weight(1), jump(ctx), dayOr(run + " T.")) : Column(M.weight(1), { verticalArrangement: Arrangement.spacedBy(4) }, say("Serie", 15, FontWeight.Normal, K.soft), say(run + " T.", 15, FontWeight.Bold, K.ink))),
          say(WORD[mood], 28, FontWeight.Bold, MOODS[mood], M, { autoSize: TextAutoSize.StepBased({ minFontSize: 17, maxFontSize: 28 }) }),
          Row(M.fillMaxWidth().padding({ top: 4 }), { verticalAlignment: middle }, minus(ctx, n), Row(M.weight(1), { verticalAlignment: middle, horizontalArrangement: Arrangement.Center }, side < 124 && n > 9 ? null : glass(n, M.size(16, 28)), Spacer(M.width(2)), waterCount(n, 13)), plus(ctx))),
        low ? habitList(ctx, M.weight(1).fillMaxHeight(), fits(H - 24))
          : Column(M.weight(1).fillMaxHeight(), nav(ctx, M.fillMaxWidth(), W - 2 * E - side - 8),
            W < 320 ? habitList(ctx, M.weight(1).fillMaxWidth(), fits(H - 66)) : HABITS.map(h => habitRow(ctx, h, M.fillMaxWidth().weight(1))))));
    }
    if (f === "small") {
      const thin = W < 175, bs = H < 190 || thin ? 32 : W < 205 ? 36 : 44, head = thin && H >= 190 ? 50 : bs;
      return root(Column(M.fillMaxSize().padding({ horizontal: E, top: E, bottom: 12 }),
        Row(M.fillMaxWidth(), { verticalAlignment: middle, horizontalArrangement: Arrangement.spacedBy(thin ? 8 : 6) }, octopus(mood, M.size(bs), beat),
          thin ? Column(M.weight(1), pill(ctx, M.fillMaxWidth()), H >= 190 ? say("Serie " + run, 13, FontWeight.Normal, K.soft) : null)
            : [Column(M.weight(1), say(WORD[mood], W < 205 ? 15 : 17, FontWeight.Bold, K.ink), dayOr("Serie " + run)), jump(ctx)]),
        habitList(ctx, M.weight(1).padding({ vertical: 4 }), fits(H - 32 - head - 44)),
        water(ctx, M.fillMaxWidth(), H < 190 ? 28 : 36)));
    }
    if (f === "tall") {
      const flat = H < (W >= 170 ? 470 : 350), rows = Math.min(HABITS.length, fits(H - (flat ? 238 : 262))), bs = Math.max(48, Math.min(W - 2 * E, H - 252 - rows * pitch * scale));
      return root(Column(M.fillMaxSize().padding({ horizontal: E, vertical: 16 }), { horizontalAlignment: Alignment.CenterHorizontally },
        flat ? Row(M.fillMaxWidth().weight(1), { verticalAlignment: middle, horizontalArrangement: Arrangement.spacedBy(8) }, octopus(mood, M.size(W >= 170 ? 56 : 40), beat),
          Column(M.weight(1), say(WORD[mood], 20, FontWeight.Bold, MOODS[mood], M, { autoSize: TextAutoSize.StepBased({ minFontSize: 12, maxFontSize: 20 }) }), say("Serie " + run, W >= 170 ? 15 : 13, FontWeight.Bold, K.ink)))
          : [Column(M.fillMaxWidth(), say(WORD[mood], 28, FontWeight.Bold, MOODS[mood]), series(15)),
            Box(M.weight(1).fillMaxWidth(), { contentAlignment: Alignment.Center }, octopus(mood, M.size(Math.min(bs, 140)), beat))],
        nav(ctx, M.fillMaxWidth(), W - 2 * E),
        habitList(ctx, M.fillMaxWidth().height(rows * pitch * scale), rows),
        water(ctx, M.fillMaxWidth().padding({ vertical: 4 }), H < 360 ? 32 : W < 200 ? 42 : 52),
        week(ctx, M.fillMaxWidth())));
    }
    const lines = Math.ceil(HABITS.length / 2), tight = W < 300, grid = Math.min(lines * 52, Math.max(lines * 40, H * 0.24)), low = H < 370;
    return root(Column(M.fillMaxSize().padding({ horizontal: E, vertical: 16 }),
      Row(M.fillMaxWidth().weight(1), { verticalAlignment: middle, horizontalArrangement: Arrangement.spacedBy(tight ? 8 : 12) }, octopus(mood, M.size(Math.max(52, Math.min(150, W * 0.42, H - (low ? 290 : 322) * scale))), beat),
        Column(M.weight(1), say(WORD[mood], 28, FontWeight.Bold, MOODS[mood], M, { autoSize: TextAutoSize.StepBased({ minFontSize: 17, maxFontSize: 28 }) }),
          low ? dayOr("Serie " + days(run)) : say("Serie " + days(run) + " · " + status, 13, FontWeight.Normal, K.soft, M, { maxLines: 2 })),
        low ? jump(ctx) : null),
      low ? null : nav(ctx, M.fillMaxWidth(), W - 2 * E),
      tight ? habitList(ctx, M.fillMaxWidth().height(2 * pitch * scale), 2) : habitGrid(ctx, M.fillMaxWidth().height(grid * scale).padding({ vertical: 4 })),
      water(ctx, M.fillMaxWidth(), H >= 370 ? 60 : 36),
      Spacer(M.height(8)),
      week(ctx, M.fillMaxWidth())));
  },
};
