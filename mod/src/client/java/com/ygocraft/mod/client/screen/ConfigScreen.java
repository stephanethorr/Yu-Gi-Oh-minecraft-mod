package com.ygocraft.mod.client.screen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.ygocraft.core.config.ConfigEditor;
import com.ygocraft.core.config.ConfigEditor.Setting;
import com.ygocraft.core.config.ConfigEditor.Type;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.client.ClientConfig;
import com.ygocraft.mod.client.api.Theme;
import com.ygocraft.mod.client.data.ClientCardData;
import com.ygocraft.mod.client.duel.DuelLayout.Rect;
import com.ygocraft.mod.client.network.YgoClientNetworking;
import com.ygocraft.mod.config.ServerConfigLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * {@code /ygo config} (opérateurs) : les réglages de server.json par onglets. Rien n'est envoyé avant
 * « Enregistrer » ; le serveur revérifie le droit et chaque valeur.
 */
public final class ConfigScreen extends Screen {
    private static final int TEXT = Theme.TEXT, DIM = Theme.DIM, GOLD = Theme.GOLD, BAD = Theme.RED;
    private static final List<String> SECTIONS = ConfigEditor.SETTINGS.stream().map(Setting::section).distinct().toList();
    /** Critères d'une règle de banlist ; valeurs vides = à saisir (nombre, texte ou carte). */
    private static final Map<String, List<String>> CRITERIA = criteria();

    private static Map<String, List<String>> criteria() {
        Map<String, List<String>> m = new LinkedHashMap<>();
        m.put("kind", names(com.ygocraft.engine.card.CardKind.values()));
        m.put("frame", names(com.ygocraft.engine.card.MonsterFrame.values()));
        m.put("race", names(com.ygocraft.engine.card.MonsterRace.values()));
        m.put("attribute", names(com.ygocraft.engine.card.Attribute.values()));
        m.put("ability", names(com.ygocraft.engine.card.MonsterAbility.values()));
        m.put("spell_type", names(java.util.Arrays.stream(com.ygocraft.engine.card.SpellType.values()).filter(t -> t != com.ygocraft.engine.card.SpellType.PENDULUM).toArray(com.ygocraft.engine.card.SpellType[]::new)));
        m.put("trap_type", names(com.ygocraft.engine.card.TrapType.values()));
        for (String k : List.of("name_contains", "ids", "atk_min", "atk_max", "def_min", "def_max", "level_min", "level_max",
                "rank_min", "rank_max", "link_min", "link_max")) m.put(k, List.of());
        return m;
    }

    private static List<String> names(Enum<?>[] values) {
        return java.util.Arrays.stream(values).map(e -> e.name().toLowerCase(Locale.ROOT)).toList();
    }

    private record Hit(Rect rect, Runnable onClick) {}
    private record Entry(String label, JsonElement value) {}

    private final JsonObject defaults = ServerConfigLoader.defaultJson();
    private JsonObject file = new JsonObject();
    private String version = "";
    private List<String> sets = List.of(), boosters = List.of();
    private final Map<String, JsonElement> edits = new LinkedHashMap<>();
    private String tab = SECTIONS.getFirst(), open = "", status = "", statusDetail = "";
    private int scroll, maxScroll, criterion, choice;
    private JsonObject rule = new JsonObject();
    private final Map<String, EditBox> boxes = new LinkedHashMap<>();
    private EditBox search, value;
    private final List<Hit> hits = new ArrayList<>();
    private boolean syncing;

    public ConfigScreen(Message.ConfigState state) {
        super(Component.translatable("ygocraft.config.screen.title"));
        load(state);
    }

    private void load(Message.ConfigState s) {
        file = JsonParser.parseString(s.json()).getAsJsonObject();
        version = s.version();
        sets = s.sets();
        boosters = s.boosters();
    }

    /** Réponse du serveur : après un enregistrement, ou message d'erreur (les modifications sont alors gardées). */
    public void update(Message.ConfigState s) {
        if (!s.json().isEmpty()) load(s);
        status = s.statusKey();
        statusDetail = s.detail();
        if (status.equals("ygocraft.config.saved")) edits.clear();
        syncBoxes();
    }

    @Override public boolean isPauseScreen() { return false; }

    private JsonElement current(Setting s) {
        JsonElement e = edits.get(s.path());
        if (e == null) e = ConfigEditor.get(file, s.path());
        return e != null ? e : ConfigEditor.get(defaults, s.path());
    }

    private void put(Setting s, JsonElement v) {
        JsonElement saved = ConfigEditor.get(file, s.path());
        if (saved == null) saved = ConfigEditor.get(defaults, s.path());
        if (v.equals(saved) || saved != null && v.toString().equals(saved.toString())) edits.remove(s.path());
        else edits.put(s.path(), v);
        status = "";
    }

    private static String shown(JsonElement e) {
        return e == null ? "" : e.isJsonPrimitive() ? e.getAsString() : e.toString();
    }

    @Override
    protected void init() {
        boxes.clear();
        for (Setting s : ConfigEditor.SETTINGS) {
            if (s.type().isList() || s.type() == Type.BOOL || s.type() == Type.CHOICE || s.type() == Type.TYPES) continue;
            EditBox box = box(label(s), 500);
            box.setResponder(text -> {
                if (syncing) return;
                JsonElement v = new JsonPrimitive(text);
                if (s.type() == Type.INT || s.type() == Type.DECIMAL) {
                    try { v = new JsonPrimitive(new java.math.BigDecimal(text.trim())); }
                    catch (NumberFormatException ignored) {}
                }
                put(s, v);
            });
            boxes.put(s.path(), box);
        }
        search = box(Component.translatable("ygocraft.config.screen.search"), 100);
        search.setHint(Component.translatable("ygocraft.config.screen.search"));
        value = box(Component.translatable("ygocraft.config.screen.value"), 100);
        value.setHint(Component.translatable("ygocraft.config.screen.value"));
        syncBoxes();
    }

    private EditBox box(Component name, int max) {
        EditBox box = new EditBox(font, 0, 0, 100, 14, name);
        box.setMaxLength(max);
        box.visible = false;
        addRenderableWidget(box);
        return box;
    }

    private void syncBoxes() {
        syncing = true;
        boxes.forEach((path, box) -> box.setValue(shown(current(ConfigEditor.setting(path)))));
        syncing = false;
    }

    private static Component label(Setting s) { return Component.translatable("ygocraft.config.s." + s.path()); }

    private void button(GuiGraphicsExtractor g, Rect b, Component text, Theme.Style style, int mouseX, int mouseY, Runnable click) {
        Theme.button(g, font, b, text, style, true, b.contains(mouseX, mouseY));
        hits.add(new Hit(b, click));
    }

    private String fit(String s, int w) {
        return font.width(s) <= w ? s : font.plainSubstrByWidth(s, w - font.width("…")) + "…";
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        Theme.wall(g, width, height);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        hits.clear();
        int pw = Math.min(400, width - 12), px = (width - pw) / 2;
        g.text(font, title, px, 3, GOLD, true);
        int tx = px, ty = 16;
        for (String s : SECTIONS) {
            Component name = Component.translatable("ygocraft.config.tab." + s);
            int w = font.width(name) + 10;
            if (tx + w > px + pw) { tx = px; ty += 15; }
            button(g, new Rect(tx, ty, w, 13), name, s.equals(tab) ? Theme.Style.ON : Theme.Style.STD, mouseX, mouseY, () -> selectTab(s));
            tx += w + 2;
        }
        int top = ty + 17, bottom = height - 36, fixed = hits.size();
        boxes.values().forEach(b -> b.visible = false);
        search.visible = value.visible = false;
        g.enableScissor(0, top, width, bottom);
        int y = top - scroll;
        for (Setting s : ConfigEditor.SETTINGS) {
            if (!s.section().equals(tab) || s.path().startsWith("unlock.progressive.") && !progressive()) continue;
            y = drawSetting(g, s, px, y, pw, mouseX, mouseY, top, bottom) + 3;
            if (s.path().equals("unlock.current_date") && progressive()) y = drawToday(g, px, y, pw);
        }
        g.disableScissor();
        maxScroll = Math.max(0, y + scroll - bottom);
        for (int i = hits.size() - 1; i >= fixed; i--) {
            Rect r = hits.get(i).rect();
            if (r.y() < top || r.y() + r.h() > bottom) hits.remove(i);
        }
        if (!status.isEmpty()) {
            String text = Component.translatable(status).getString();
            Setting s = ConfigEditor.setting(statusDetail);
            if (s != null) text += " : " + label(s).getString();
            g.centeredText(font, fit(text, width - 8), width / 2, height - 33, status.contains(".error.") ? BAD : GOLD);
        }
        int bw = Math.min(100, (pw - 8) / 2);
        button(g, new Rect(width / 2 - bw - 2, height - 21, bw, 17), Component.translatable("ygocraft.config.screen.save", edits.size()),
                edits.isEmpty() ? Theme.Style.STD : Theme.Style.MAIN, mouseX, mouseY, this::save);
        button(g, new Rect(width / 2 + 2, height - 21, bw, 17), Component.translatable("ygocraft.config.screen.cancel"),
                Theme.Style.STD, mouseX, mouseY, this::onClose);
        Theme.scrollbar(g, px + pw + 2, top, bottom - top, scroll, bottom - top, bottom - top + maxScroll);
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        boxes.values().forEach(b -> Theme.field(g, b));
        Theme.field(g, search);
        Theme.field(g, value);
    }

    private boolean progressive() { return shown(current(ConfigEditor.setting("unlock.mode"))).equals("progressive"); }

    /** En progressif : la date atteinte aujourd'hui (telle qu'après « Enregistrer ») et la prochaine avancée. */
    private int drawToday(GuiGraphicsExtractor g, int px, int y, int pw) {
        JsonObject root = file.deepCopy(), changes = new JsonObject();
        for (var e : edits.entrySet()) {
            if (!ConfigEditor.isValid(ConfigEditor.setting(e.getKey()), e.getValue())) return y;
            changes.add(e.getKey(), e.getValue());
        }
        java.time.LocalDate today = java.time.LocalDate.now();
        ConfigEditor.apply(root, changes, today);
        var unlock = com.ygocraft.core.config.ServerConfigParser.parse(new java.io.StringReader(root.toString())).config().unlock();
        long days = Math.max(0, java.time.temporal.ChronoUnit.DAYS.between(unlock.startRealDate(), today));
        var next = unlock.startRealDate().plusDays((days / unlock.daysPerStep() + 1) * unlock.daysPerStep());
        var lines = font.split(Component.translatable("ygocraft.config.screen.today", unlock.formatDate(today).toString(),
                next.toString()), pw - 12);
        for (var line : lines) { g.text(font, line, px + 6, y + 1, GOLD, false); y += font.lineHeight; }
        return y + 4;
    }

    /** Un interrupteur par type de monstres (2 rangées de 3) : rouge = interdit dans les decks. */
    private void drawTypes(GuiGraphicsExtractor g, Setting s, JsonElement now, int px, int y, int pw, int mouseX, int mouseY) {
        JsonArray banned = now instanceof JsonArray a ? a : new JsonArray();
        var types = com.ygocraft.core.config.ServerConfig.BANNABLE_TYPES;
        int w = (pw - 16) / 3;
        for (int i = 0; i < types.size(); i++) {
            var v = new JsonPrimitive(types.get(i).name().toLowerCase(Locale.ROOT));
            boolean on = banned.contains(v);
            Component name = Component.translatable("ygocraft.frame." + v.getAsString());
            button(g, new Rect(px + 6 + i % 3 * (w + 2), y + i / 3 * 17, w, 14),
                    Component.translatable(on ? "ygocraft.config.type.button_banned" : "ygocraft.config.type.button_allowed", name),
                    on ? Theme.Style.DANGER : Theme.Style.ON, mouseX, mouseY, () -> {
                        JsonArray list = banned.deepCopy();
                        if (!list.remove(v)) list.add(v);
                        put(s, list);
                    });
        }
    }

    private int drawSetting(GuiGraphicsExtractor g, Setting s, int px, int y, int pw, int mouseX, int mouseY, int top, int bottom) {
        var desc = font.split(Component.translatable("ygocraft.config.s." + s.path() + ".desc"), pw - 12);
        boolean types = s.type() == Type.TYPES;
        int h = 22 + desc.size() * font.lineHeight + 2 + (types ? 34 : 0);
        JsonElement now = current(s);
        boolean valid = ConfigEditor.isValid(s, now);
        Theme.panel(g, new Rect(px, y, pw, h), false);
        int cw = Math.min(130, pw / 2), cx = px + pw - cw - 48;
        g.text(font, fit(label(s).getString(), cx - px - 10), px + 6, y + 6,
                !valid ? BAD : edits.containsKey(s.path()) ? GOLD : TEXT, false);
        button(g, new Rect(px + pw - 45, y + 4, 40, 14), Component.translatable("ygocraft.config.screen.default"), Theme.Style.STD, mouseX, mouseY, () -> reset(s));
        Rect c = new Rect(cx, y + 4, cw, 14);
        if (s.type() == Type.BOOL) {
            boolean on = now != null && now.getAsBoolean();
            button(g, c, Component.translatable(on ? "ygocraft.settings.on" : "ygocraft.settings.off"), on ? Theme.Style.ON : Theme.Style.STD,
                    mouseX, mouseY, () -> put(s, new JsonPrimitive(!on)));
        } else if (s.type() == Type.CHOICE) {
            button(g, c, Component.translatable("ygocraft.config.choice." + shown(now)), Theme.Style.STD, mouseX, mouseY,
                    () -> put(s, new JsonPrimitive(s.choices().get((s.choices().indexOf(shown(now)) + 1) % s.choices().size()))));
        } else if (types) {
            drawTypes(g, s, now, px, y + 20 + desc.size() * font.lineHeight + 2, pw, mouseX, mouseY);
        } else if (s.type().isList()) {
            button(g, c, Component.translatable(open.equals(s.path()) ? "ygocraft.config.screen.close" : "ygocraft.config.screen.edit",
                    entries(s, now).size()), Theme.Style.STD, mouseX, mouseY, () -> toggle(s.path()));
        } else {
            place(boxes.get(s.path()), c.x(), c.y(), c.w(), top, bottom);
        }
        int dy = y + 20;
        for (var line : desc) { g.text(font, line, px + 6, dy, DIM, false); dy += font.lineHeight; }
        return open.equals(s.path()) ? drawList(g, s, px, y + h + 1, pw, mouseX, mouseY, top, bottom) : y + h;
    }

    private static void place(EditBox box, int x, int y, int w, int top, int bottom) {
        box.setX(x);
        box.setY(y);
        box.setWidth(w);
        box.visible = y >= top && y + 14 <= bottom;
    }

    private int line(GuiGraphicsExtractor g, String text, String sign, int px, int y, int pw, int mouseX, int mouseY, Runnable click) {
        Theme.inset(g, new Rect(px + 8, y, pw - 8, 14));
        g.text(font, fit(text, pw - 36), px + 12, y + 3, TEXT, false);
        button(g, new Rect(px + pw - 19, y, 16, 14), Component.literal(sign), sign.equals("+") ? Theme.Style.MAIN : Theme.Style.DANGER, mouseX, mouseY, click);
        return y + 15;
    }

    /** Liste ouverte : les éléments (×), la recherche par nom et les résultats (+). */
    private int drawList(GuiGraphicsExtractor g, Setting s, int px, int y, int pw, int mouseX, int mouseY, int top, int bottom) {
        for (Entry e : entries(s, current(s))) y = line(g, e.label(), "×", px, y, pw, mouseX, mouseY, () -> remove(s, e));
        if (s.type() == Type.RULES) return drawRuleBuilder(g, s, px, y, pw, mouseX, mouseY, top, bottom);
        boolean price = s.type() == Type.PRICES;
        place(search, px + 8, y + 1, pw - 8 - (price ? 64 : 0), top, bottom);
        if (price) place(value, px + pw - 60, y + 1, 60, top, bottom);
        y += 18;
        for (Entry r : results(s))
            y = line(g, r.label(), "+", px, y, pw, mouseX, mouseY, () -> add(s, r.value()));
        return y;
    }

    private int drawRuleBuilder(GuiGraphicsExtractor g, Setting s, int px, int y, int pw, int mouseX, int mouseY, int top, int bottom) {
        String key = List.copyOf(CRITERIA.keySet()).get(criterion);
        List<String> choices = CRITERIA.get(key);
        int half = (pw - 8 - 4) / 2;
        button(g, new Rect(px + 8, y + 1, half, 14), Component.translatable("ygocraft.config.rule." + key), Theme.Style.STD, mouseX, mouseY,
                () -> { criterion = (criterion + 1) % CRITERIA.size(); choice = 0; value.setValue(""); search.setValue(""); });
        Rect second = new Rect(px + 12 + half, y + 1, half, 14);
        if (!choices.isEmpty()) {
            String v = choices.get(choice % choices.size());
            button(g, second, Component.literal(valueText(key, v)), Theme.Style.STD, mouseX, mouseY, () -> choice = (choice + 1) % choices.size());
        } else if (key.equals("ids")) {
            place(search, second.x(), second.y(), second.w(), top, bottom);
        } else {
            place(value, second.x(), second.y(), second.w(), top, bottom);
        }
        y += 17;
        if (key.equals("ids")) {
            for (Entry r : cards()) y = line(g, r.label(), "+", px, y, pw, mouseX, mouseY, () -> criterion(key, r.value()));
        } else {
            button(g, new Rect(px + 8, y, pw - 8, 14), Component.translatable("ygocraft.config.screen.add_criterion"), Theme.Style.STD,
                    mouseX, mouseY, () -> {
                        String v = choices.isEmpty() ? value.getValue().trim() : choices.get(choice % choices.size());
                        if (v.isEmpty()) return;
                        JsonElement json = new JsonPrimitive(v);
                        if (key.startsWith("atk") || key.startsWith("def") || key.startsWith("level") || key.startsWith("rank")
                                || key.startsWith("link")) {
                            try { json = new JsonPrimitive(Integer.parseInt(v)); }
                            catch (NumberFormatException e) { status = "ygocraft.config.error.invalid"; statusDetail = s.path(); return; }
                        }
                        criterion(key, json);
                        value.setValue("");
                    });
            y += 15;
        }
        if (!rule.isEmpty()) y = line(g, ruleText(rule), "×", px, y, pw, mouseX, mouseY, () -> rule = new JsonObject());
        if (!rule.isEmpty()) {
            button(g, new Rect(px + 8, y, pw - 8, 14), Component.translatable("ygocraft.config.screen.add_rule"), Theme.Style.MAIN, mouseX, mouseY,
                    () -> { add(s, rule); rule = new JsonObject(); });
            y += 15;
        }
        return y;
    }

    /** Ajoute au critère de la règle en préparation (plusieurs valeurs = l'une d'elles). */
    private void criterion(String key, JsonElement v) {
        boolean bound = key.endsWith("_min") || key.endsWith("_max");
        if (bound || !rule.has(key)) { rule.add(key, v); return; }
        JsonElement old = rule.get(key);
        JsonArray all = new JsonArray();
        if (old.isJsonArray()) all.addAll(old.getAsJsonArray());
        else all.add(old);
        if (!all.contains(v)) all.add(v);
        rule.add(key, all);
    }

    private String ruleText(JsonObject r) {
        List<String> parts = new ArrayList<>();
        for (var e : r.entrySet()) {
            if (e.getKey().startsWith("_")) continue;
            var values = e.getValue().isJsonArray() ? e.getValue().getAsJsonArray().asList() : List.of(e.getValue());
            parts.add(Component.translatable("ygocraft.config.rule." + e.getKey()).getString() + " "
                    + values.stream().map(v -> e.getKey().equals("ids") ? cardName(v) : valueText(e.getKey(), v.getAsString()))
                    .collect(java.util.stream.Collectors.joining(" / ")));
        }
        return String.join(" + ", parts);
    }

    /** Valeur d'un critère dans la langue du jeu (« dragon » → « Dragon ») ; nombres et texte tels quels. */
    private static String valueText(String criterion, String v) {
        if (CRITERIA.getOrDefault(criterion, List.of()).isEmpty()) return v;
        String prefix = criterion.equals("kind") ? "binder.kind" : criterion;
        return Component.translatable("ygocraft." + prefix + "." + v.toLowerCase(Locale.ROOT)).getString();
    }

    private static String cardName(JsonElement id) {
        try {
            var card = ClientCardData.get(id.getAsLong(), ClientConfig.cardLanguage());
            return (card == null ? "?" : card.name()) + " (" + id.getAsString() + ")";
        } catch (RuntimeException e) {
            return id.toString();
        }
    }

    private String setOrBooster(String id) {
        for (String s : sets) if (s.startsWith(id + "|")) return s.substring(id.length() + 1) + " (" + id + ")";
        for (String b : boosters) if (b.startsWith(id + "|")) return b.substring(b.indexOf('|', id.length() + 1) + 1) + " (" + id + ")";
        return id.matches("\\d+") ? cardName(new JsonPrimitive(id)) : id;
    }

    private List<Entry> entries(Setting s, JsonElement now) {
        List<Entry> out = new ArrayList<>();
        if (now == null) return out;
        if (s.type() == Type.PRICES) {
            if (now.isJsonObject()) for (var e : now.getAsJsonObject().entrySet())
                out.add(new Entry(setOrBooster(e.getKey()) + " : " + shown(e.getValue()), new JsonPrimitive(e.getKey())));
        } else if (now.isJsonArray()) {
            for (JsonElement e : now.getAsJsonArray()) out.add(new Entry(switch (s.type()) {
                case CARDS -> cardName(e);
                case RULES -> e.isJsonObject() ? ruleText(e.getAsJsonObject()) : e.toString();
                default -> setOrBooster(shown(e));
            }, e));
        }
        return out;
    }

    private List<Entry> cards() {
        return ClientCardData.search(search.getValue(), ClientConfig.cardLanguage(), 8).stream()
                .map(c -> new Entry(c.name() + " (" + c.id() + ")", new JsonPrimitive(c.id()))).toList();
    }

    private List<Entry> results(Setting s) {
        if (s.type() == Type.CARDS) return cards();
        String q = search.getValue().toLowerCase(Locale.ROOT).trim();
        Map<String, String> found = new LinkedHashMap<>();                     // identifiant → libellé
        if (s.type() == Type.UNLOCKS) {
            for (String set : sets) {
                String[] p = set.split("\\|", 2);
                found.put(p[0], p[1] + " (" + p[0] + ")");
            }
        } else {
            for (String booster : boosters) {
                String[] p = booster.split("\\|", 3);
                if (s.type() == Type.CATEGORIES) found.put(p[1], p[1]);
                else found.put(p[0], p[2] + " (" + p[0] + ")");
            }
        }
        // sans texte, tout est proposé (la page défile) sauf ce qui est déjà dans la liste ; les cartes (des milliers) se cherchent
        var chosen = current(s) instanceof JsonArray a ? a : new JsonArray();
        List<Entry> out = new ArrayList<>(found.entrySet().stream()
                .filter(e -> !chosen.contains(new JsonPrimitive(e.getKey())))
                .filter(e -> e.getValue().toLowerCase(Locale.ROOT).contains(q))
                .sorted(Map.Entry.comparingByValue(String.CASE_INSENSITIVE_ORDER))
                .map(e -> new Entry(e.getValue(), new JsonPrimitive(e.getKey()))).toList());
        if (s.type() == Type.UNLOCKS)
            for (Entry c : cards()) out.add(new Entry(c.label(), new JsonPrimitive(c.value().getAsString())));   // ID en texte
        return out;
    }

    private void add(Setting s, JsonElement v) {
        if (s.type() == Type.PRICES) {
            JsonObject prices = current(s) instanceof JsonObject o ? o.deepCopy() : new JsonObject();
            long price;
            try { price = Long.parseLong(value.getValue().trim()); }
            catch (NumberFormatException e) { status = "ygocraft.config.error.invalid"; statusDetail = s.path(); return; }
            prices.addProperty(v.getAsString(), price);
            put(s, prices);
        } else {
            JsonArray list = current(s) instanceof JsonArray a ? a.deepCopy() : new JsonArray();
            if (!list.contains(v)) list.add(v);
            put(s, list);
        }
    }

    private void remove(Setting s, Entry e) {
        if (s.type() == Type.PRICES) {
            JsonObject prices = current(s).getAsJsonObject().deepCopy();
            prices.remove(e.value().getAsString());
            put(s, prices);
        } else {
            JsonArray list = current(s).getAsJsonArray().deepCopy();
            list.remove(e.value());
            put(s, list);
        }
    }

    private void reset(Setting s) {
        JsonElement def = ConfigEditor.get(defaults, s.path());
        put(s, def.deepCopy());
        syncBoxes();
    }

    private void toggle(String path) {
        open = open.equals(path) ? "" : path;
        rule = new JsonObject();
        search.setValue("");
        value.setValue(path.equals("boosters.price_overrides") ? "100" : "");
    }

    private void selectTab(String section) {
        tab = section;
        scroll = 0;
        open = "";
        setFocused(null);
    }

    private void save() {
        if (edits.isEmpty()) return;
        for (var e : edits.entrySet()) {
            if (!ConfigEditor.isValid(ConfigEditor.setting(e.getKey()), e.getValue())) {
                status = "ygocraft.config.error.invalid";
                statusDetail = e.getKey();
                return;
            }
        }
        JsonObject changes = new JsonObject();
        edits.forEach(changes::add);
        status = "ygocraft.config.screen.saving";
        YgoClientNetworking.send(new Message.ConfigSave(version, changes.toString()));
    }

    @Override
    public void onClose() { Minecraft.getInstance().gui.setScreen(null); }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = (int) Math.max(0, Math.min(maxScroll, scroll - scrollY * 24));
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (Hit h : List.copyOf(hits)) if (h.rect().contains(event.x(), event.y())) { h.onClick().run(); return true; }
        return super.mouseClicked(event, doubleClick);
    }

    // ------------------------------------------------------------------ pour les tests

    public void testTab(String section) { selectTab(section); }

    public void testOpenList(String path, String query) { toggle(path); search.setValue(query); }

    public void testAddFirstResult(String path) { Setting s = ConfigEditor.setting(path); add(s, results(s).getFirst().value()); }

    public void testType(String path, String text) { boxes.get(path).setValue(text); }

    public void testScrollToBottom() { scroll = maxScroll; }

    public void testChoose(String path, String choice) { put(ConfigEditor.setting(path), new JsonPrimitive(choice)); }

    public void testSave() { save(); }

    public String testStatus() { return status; }
}
