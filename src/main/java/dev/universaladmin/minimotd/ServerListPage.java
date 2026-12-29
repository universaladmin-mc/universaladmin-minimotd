package dev.universaladmin.minimotd;

import dev.universaladmin.action.ActionId;
import dev.universaladmin.core.UniversalAdmin;
import dev.universaladmin.gui.AbstractGuiPage;
import dev.universaladmin.gui.GuiActions;
import dev.universaladmin.gui.GuiButton;
import dev.universaladmin.gui.GuiForm;
import dev.universaladmin.gui.GuiGlass;
import dev.universaladmin.gui.GuiItem;
import dev.universaladmin.gui.GuiPageId;
import dev.universaladmin.gui.GuiRenderContext;
import dev.universaladmin.gui.GuiRows;
import dev.universaladmin.gui.GuiTextInput;
import dev.universaladmin.localization.MessageService;
import dev.universaladmin.permission.PermissionNode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * The extension's page in the menu: the entry in the server list as it looks
 * now and during maintenance, and what can be changed about it. Whoever may
 * only look sees the same page without the clicks.
 */
final class ServerListPage extends AbstractGuiPage {

    static final GuiPageId ID = GuiPageId.of("minimotd", "home");

    private static final int LONGEST_TEXT = 500;
    /** What the game shows of a text. */
    private static final int LINES_SHOWN = 2;

    private final UniversalAdmin platform;
    private final ServerList list;

    ServerListPage(UniversalAdmin platform, ServerList list) {
        super(ID, platform.guiFramework(), platform.messages());
        this.platform = platform;
        this.list = list;
    }

    @Override
    protected boolean mayOpen(Player viewer) {
        return viewer.hasPermission(MiniMotdActions.VIEW_PERMISSION.value());
    }

    @Override
    protected Component title(Player viewer) {
        return text("minimotd.gui.title");
    }

    /** Players come and go, and time runs. */
    @Override
    public boolean live() {
        return true;
    }

    @Override
    protected void renderContent(GuiRenderContext context) {
        Player viewer = context.viewer();
        list.icon().refresh();
        GuiRows.place(context.view(), viewer, 0, 0, GuiGlass.CYAN, text("minimotd.gui.row.list"),
                List.of(GuiButton.display(now()), GuiButton.display(duringMaintenance())));
        GuiRows.place(context.view(), viewer, 1, 0, GuiGlass.ORANGE, text("minimotd.gui.row.maintenance"),
                List.of(showMaintenance(viewer), texts(viewer), end(viewer), GuiButton.display(icon())));
        GuiRows.place(context.view(), viewer, 2, 0, GuiGlass.LIGHT_BLUE, text("minimotd.gui.row.vanished"),
                List.of(GuiButton.display(vanished(viewer))));
        GuiRows.place(context.view(), viewer, 3, 0, GuiGlass.YELLOW, text("minimotd.gui.row.minimotd"), miniMotd());
    }

    // --- The entry itself ----------------------------------------------------

    private GuiItem now() {
        List<Component> lore = new ArrayList<>();
        OwnEntry.Answer answer = list.entry().latest();
        if (answer == null) {
            lore.add(text("gui.loading"));
        } else if (answer.onlyForProxies()) {
            lore.add(text("minimotd.gui.now.proxy-protocol-1"));
            lore.add(text("minimotd.gui.now.proxy-protocol-2"));
        } else if (answer.entry() == null) {
            lore.add(text("minimotd.gui.now.no-answer"));
            lore.add(text("minimotd.gui.now.problem", answer.problem()));
        } else {
            lore.addAll(entry(answer.entry()));
        }
        if (list.behindProxy()) {
            lore.add(Component.empty());
            lore.add(text("minimotd.gui.now.proxy-1"));
            lore.add(text("minimotd.gui.now.proxy-2"));
        }
        return GuiItem.of(Material.OAK_SIGN, text("minimotd.gui.now.name"), lore);
    }

    private List<Component> entry(ListEntry entry) {
        List<Component> lore = new ArrayList<>(shown(entry.text()));
        lore.add(Component.empty());
        if (entry.protocol() == ServerListListener.NO_CLIENTS_PROTOCOL) {
            lore.add(text("minimotd.gui.now.instead", coloured(entry.version())));
        } else if (entry.online() == ListEntry.HIDDEN) {
            lore.add(text("minimotd.gui.now.count-hidden"));
        } else {
            lore.add(text("minimotd.gui.now.count", String.valueOf(entry.online()), String.valueOf(entry.max())));
        }
        lore.add(entry.names().isEmpty()
                ? text("minimotd.gui.now.no-names")
                : text("minimotd.gui.now.names", String.join(", ", entry.names())));
        return lore;
    }

    private GuiItem duringMaintenance() {
        List<Component> lore = new ArrayList<>();
        list.maintenanceLines().ifPresentOrElse(
                lines -> lore.addAll(shown(lines)), () -> lore.add(text("minimotd.gui.during.no-text")));
        lore.add(Component.empty());
        lore.add(list.insteadOfCount().map(instead -> text("minimotd.gui.now.instead", coloured(instead)))
                .orElseGet(() -> text("minimotd.gui.during.count-stays")));
        lore.add(text(list.maintenance().getAsBoolean() ? "minimotd.gui.during.on" : "minimotd.gui.during.off"));
        return GuiItem.of(Material.PAINTING, text("minimotd.gui.during.name"), lore);
    }

    /** What stands in place of the count is a text with colour codes. */
    private static Object coloured(String text) {
        return MessageService.markup(
                MiniMessage.miniMessage().serialize(LegacyComponentSerializer.legacySection().deserialize(text)));
    }

    private static List<Component> shown(Component text) {
        return TextLines.of(text).stream().limit(LINES_SHOWN).toList();
    }

    // --- What can be changed -------------------------------------------------

    private GuiButton showMaintenance(Player viewer) {
        boolean on = list.settings().get(MiniMotdSettings.MAINTENANCE);
        return changing(viewer, MiniMotdActions.MAINTENANCE_PERMISSION, on ? Material.LIME_DYE : Material.GRAY_DYE,
                text(on ? "minimotd.gui.maintenance.on" : "minimotd.gui.maintenance.off"),
                List.of(text("minimotd.gui.maintenance.hint")),
                on ? "minimotd.gui.click.off" : "minimotd.gui.click.on",
                () -> run(viewer, MiniMotdActions.SHOW_MAINTENANCE, !on));
    }

    /** Only to look at: they are always left out. */
    private GuiItem vanished(Player viewer) {
        List<Component> lore = new ArrayList<>(List.of(text("minimotd.gui.vanished.hint")));
        list.vanishedOnlineFor(node -> viewer.hasPermission(node.value())).ifPresent(
                vanished -> lore.add(text("minimotd.gui.vanished.online", String.valueOf(vanished))));
        return GuiItem.of(Material.ENDER_EYE, text("minimotd.gui.vanished.name"), lore);
    }

    private GuiButton texts(Player viewer) {
        return changing(viewer, MiniMotdActions.TEXTS_PERMISSION, Material.WRITABLE_BOOK, text("minimotd.gui.texts.name"),
                List.of(text("minimotd.gui.texts.hint")), "minimotd.gui.click.edit", () -> editTexts(viewer));
    }

    private void editTexts(Player viewer) {
        MaintenanceText.Texts now = MiniMotdSettings.texts(list.settings());
        GuiForm.Builder form = GuiForm.builder(text("minimotd.gui.texts.name")).message(text("minimotd.gui.texts.help"));
        field(form, "line1", "minimotd.gui.texts.line-1", now.line1());
        field(form, "line2", "minimotd.gui.texts.line-2", now.line2());
        field(form, "line2_with_end", "minimotd.gui.texts.line-2-with-end", now.line2WithEnd());
        field(form, "instead_of_count", "minimotd.gui.texts.instead", now.insteadOfCount());
        form.open(viewer, text("gui.confirm"), text("gui.cancel"),
                typed -> run(viewer, MiniMotdActions.SET_TEXTS, new MaintenanceText.Texts(typed.text("line1"),
                        typed.text("line2"), typed.text("line2_with_end"), typed.text("instead_of_count"))),
                () -> open(viewer));
    }

    /** The game refuses a field that is shorter than what is already in it. */
    private void field(GuiForm.Builder form, String key, String label, String now) {
        form.text(key, text(label), now, Math.max(LONGEST_TEXT, now.length()));
    }

    private GuiButton end(Player viewer) {
        Instant now = Instant.now();
        Optional<Instant> end = list.notes().current().endAfter(now);
        Component state = end.map(at -> text("minimotd.gui.end.known", list.words().moment(at, now),
                list.words().remaining(Duration.between(now, at)))).orElseGet(() -> text("minimotd.gui.end.unknown"));
        if (!list.maintenance().getAsBoolean()) {
            return GuiButton.display(GuiItem.of(Material.CLOCK, text("minimotd.gui.end.name"),
                    List.of(text("minimotd.gui.end.no-maintenance"))));
        }
        return changing(viewer, MiniMotdActions.END_PERMISSION, Material.CLOCK, text("minimotd.gui.end.name"), List.of(state),
                "minimotd.gui.click.edit", () -> GuiTextInput.request(viewer, text("minimotd.gui.end.name"),
                        text("minimotd.gui.end.prompt"), "", text("gui.confirm"), text("gui.cancel"),
                        typed -> run(viewer, MiniMotdActions.SET_END, typed), () -> open(viewer)));
    }

    private GuiItem icon() {
        return GuiItem.of(Material.ITEM_FRAME, text("minimotd.gui.icon.name"), List.of(
                text(list.icon().current().isPresent() ? "minimotd.gui.icon.own" : "minimotd.gui.icon.usual"),
                text("minimotd.gui.icon.hint-1"), text("minimotd.gui.icon.hint-2", OwnIcon.FILE_NAME)));
    }

    private List<GuiButton> miniMotd() {
        Optional<String> version = list.miniMotd().version();
        if (version.isEmpty()) {
            return List.of(GuiButton.display(GuiItem.of(Material.NAME_TAG, text("minimotd.gui.minimotd.missing"),
                    List.of(text("minimotd.gui.minimotd.missing-hint")))));
        }
        return List.of(
                GuiButton.display(GuiItem.of(Material.NAME_TAG, text("minimotd.gui.minimotd.running", version.get()),
                        List.of(text("minimotd.gui.minimotd.files-1"), text("minimotd.gui.minimotd.files-2")))),
                new GuiButton(GuiItem.of(Material.REPEATER, text("minimotd.gui.reload.name"),
                        List.of(text("minimotd.gui.reload.hint"), text("minimotd.gui.click.reload"))),
                        MiniMotdActions.RELOAD_PERMISSION, click -> run(click.viewer(), MiniMotdActions.RELOAD, null)));
    }

    /** A button for whoever has the permission, for everybody else only what it shows. */
    private GuiButton changing(Player viewer, PermissionNode permission, Material material, Component name, List<Component> lore,
            String hint, Runnable onClick) {
        if (!viewer.hasPermission(permission.value())) {
            return GuiButton.display(GuiItem.of(material, name, lore));
        }
        List<Component> hinted = new ArrayList<>(lore);
        hinted.add(text(hint));
        return new GuiButton(GuiItem.of(material, name, hinted), permission, click -> onClick.run());
    }

    private void run(Player viewer, ActionId action, Object input) {
        GuiActions.runAndReport(platform.actionExecutor(), platform.scheduler(), platform.messages(), viewer, action, input, null,
                () -> {
                    list.entry().outdated();
                    open(viewer);
                });
    }
}
