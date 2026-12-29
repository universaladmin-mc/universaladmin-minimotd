package dev.universaladmin.minimotd;

import dev.universaladmin.action.Action;
import dev.universaladmin.action.ActionContext;
import dev.universaladmin.action.ActionDefinition;
import dev.universaladmin.action.ActionId;
import dev.universaladmin.action.ActionResult;
import dev.universaladmin.action.ActionResult.FailureReason;
import dev.universaladmin.action.AuditDetails;
import dev.universaladmin.core.UniversalAdmin;
import dev.universaladmin.localization.MessageKey;
import dev.universaladmin.permission.PermissionNode;
import dev.universaladmin.settings.SettingChange;
import dev.universaladmin.settings.SettingKey;
import dev.universaladmin.settings.SettingParseException;
import dev.universaladmin.settings.SettingsService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Everything staff can change here - the menu and the command only start one of these. */
final class MiniMotdActions {

    static final ActionId SHOW_MAINTENANCE = id("maintenance.show");
    static final ActionId SET_TEXTS = id("maintenance.texts");
    static final ActionId SET_END = id("maintenance.end");
    static final ActionId HIDE_VANISHED = id("vanished.hide");
    static final ActionId RELOAD = id("reload");

    static final PermissionNode VIEW_PERMISSION = node("view");
    static final PermissionNode MAINTENANCE_PERMISSION = node("maintenance");
    static final PermissionNode TEXTS_PERMISSION = node("texts");
    static final PermissionNode END_PERMISSION = node("end");
    static final PermissionNode VANISHED_PERMISSION = node("vanished");
    static final PermissionNode RELOAD_PERMISSION = node("reload");

    private static final String MODULE = MiniMotdModule.ID.key().name();

    private MiniMotdActions() {
    }

    private static ActionId id(String name) {
        return ActionId.of("minimotd", name);
    }

    private static PermissionNode node(String name) {
        return PermissionNode.of("universaladmin.minimotd." + name);
    }

    static ActionDefinition<Boolean, List<SettingChange>> showMaintenance(UniversalAdmin platform) {
        return switchOf(platform, SHOW_MAINTENANCE, MAINTENANCE_PERMISSION, MiniMotdSettings.MAINTENANCE, "maintenance",
                "Maintenance text in the server list");
    }

    static ActionDefinition<Boolean, List<SettingChange>> hideVanished(UniversalAdmin platform) {
        return switchOf(platform, HIDE_VANISHED, VANISHED_PERMISSION, MiniMotdSettings.HIDE_VANISHED, "vanished",
                "Vanished players hidden from the server list");
    }

    private static ActionDefinition<Boolean, List<SettingChange>> switchOf(UniversalAdmin platform, ActionId id,
            PermissionNode permission, SettingKey<Boolean> setting, String texts, String summary) {
        return ActionDefinition.builder(new ChangeSettings<Boolean>(id, platform,
                        on -> Map.of(setting.configPath(), Boolean.toString(on)),
                        on -> MessageKey.of("minimotd.result." + texts + "-" + onOff(on))))
                .permission(permission)
                .module(MODULE)
                .auditSummary(on -> summary + ": " + onOff(on))
                .auditArgs(on -> List.of("text:minimotd.audit." + onOff(on)))
                .auditDetails((on, result) -> changes(result))
                .build();
    }

    static ActionDefinition<MaintenanceText.Texts, List<SettingChange>> setTexts(UniversalAdmin platform) {
        return ActionDefinition.builder(new ChangeSettings<>(SET_TEXTS, platform, MiniMotdSettings::values,
                        texts -> MessageKey.of("minimotd.result.texts")))
                .permission(TEXTS_PERMISSION)
                .module(MODULE)
                .auditSummary(texts -> "Changed the maintenance text in the server list")
                .auditDetails((texts, result) -> changes(result))
                .build();
    }

    static ActionDefinition<String, EndTime> setEnd(
            MaintenanceNotes notes, BooleanSupplier maintenance, TimeWords words, Clock clock) {
        return ActionDefinition.builder(new SetEnd(notes, maintenance, words, clock))
                .permission(END_PERMISSION)
                .module(MODULE)
                .auditSummary(typed -> "Expected end of the maintenance: " + typed)
                .auditArgs(typed -> List.of(typed.isBlank() ? "-" : typed))
                .auditDetails((typed, result) -> result instanceof ActionResult.Success<EndTime> success
                        ? AuditDetails.builder().newValue(String.valueOf(success.value().at())).build()
                        : AuditDetails.EMPTY)
                .build();
    }

    static ActionDefinition<Void, Void> reload(UniversalAdmin platform, MiniMotd miniMotd) {
        return ActionDefinition.builder(new Reload(platform, miniMotd))
                .permission(RELOAD_PERMISSION)
                .module(MODULE)
                .auditSummary(nothing -> "Reloaded MiniMOTD")
                .build();
    }

    private static String onOff(boolean on) {
        return on ? "on" : "off";
    }

    /** Before and after of what has really changed. */
    private static AuditDetails changes(ActionResult<List<SettingChange>> result) {
        if (!(result instanceof ActionResult.Success<List<SettingChange>> success) || success.value().isEmpty()) {
            return AuditDetails.EMPTY;
        }
        return AuditDetails.builder()
                .oldValue(joined(success.value(), SettingChange::oldValue))
                .newValue(joined(success.value(), SettingChange::newValue))
                .build();
    }

    private static String joined(List<SettingChange> changes, Function<SettingChange, String> value) {
        return changes.stream().map(value).collect(Collectors.joining(" | "));
    }

    /** Writes settings into {@code config.yml} - only those that are different. */
    private static final class ChangeSettings<I> implements Action<I, List<SettingChange>> {

        private final ActionId id;
        private final UniversalAdmin platform;
        private final Function<I, Map<String, String>> values;
        private final Function<I, MessageKey> done;

        ChangeSettings(ActionId id, UniversalAdmin platform, Function<I, Map<String, String>> values, Function<I, MessageKey> done) {
            this.id = id;
            this.platform = platform;
            this.values = values;
            this.done = done;
        }

        @Override
        public ActionId id() {
            return id;
        }

        @Override
        public CompletableFuture<ActionResult<List<SettingChange>>> execute(ActionContext context, I input) {
            SettingsService settings = platform.settings();
            return platform.scheduler().supplyAsync(() -> {
                List<SettingChange> changes = new ArrayList<>();
                for (Map.Entry<String, String> value : values.apply(input).entrySet()) {
                    try {
                        if (!isAlready(settings, value.getKey(), value.getValue())) {
                            changes.add(settings.set(value.getKey(), value.getValue()));
                        }
                    } catch (SettingParseException e) {
                        return ActionResult.failure(FailureReason.VALIDATION,
                                MessageKey.of("minimotd.error.not-saved"), value.getKey(), e.getMessage());
                    } catch (RuntimeException e) {
                        // The file could not be written; UniversalAdmin has left it as it was.
                        return ActionResult.failure(FailureReason.INTERNAL_ERROR,
                                MessageKey.of("minimotd.error.not-saved"), value.getKey(), String.valueOf(e.getMessage()));
                    }
                }
                return ActionResult.success(List.copyOf(changes), done.apply(input));
            });
        }

        private boolean isAlready(SettingsService settings, String path, String value) {
            return platform.settingRegistry().byPath(path).map(settings::display).filter(value::equals).isPresent();
        }
    }

    /** Says when the maintenance should be over, or that nobody knows - as typed, see {@link EndTime}. */
    static final class SetEnd implements Action<String, EndTime> {

        private final MaintenanceNotes notes;
        private final BooleanSupplier maintenance;
        private final TimeWords words;
        private final Clock clock;

        SetEnd(MaintenanceNotes notes, BooleanSupplier maintenance, TimeWords words, Clock clock) {
            this.notes = notes;
            this.maintenance = maintenance;
            this.words = words;
            this.clock = clock;
        }

        @Override
        public ActionId id() {
            return SET_END;
        }

        @Override
        public CompletableFuture<ActionResult<EndTime>> execute(ActionContext context, String typed) {
            return CompletableFuture.completedFuture(set(typed));
        }

        private ActionResult<EndTime> set(String typed) {
            Instant now = clock.instant();
            Optional<EndTime> end = EndTime.parse(typed, now, clock.getZone());
            if (end.isEmpty()) {
                return ActionResult.failure(FailureReason.VALIDATION, MessageKey.of("minimotd.error.end"), typed);
            }
            if (!maintenance.getAsBoolean()) {
                return ActionResult.failure(FailureReason.CONFLICT, MessageKey.of("minimotd.error.no-maintenance"));
            }
            Instant at = end.get().at();
            notes.change(info -> info.withEnd(at));
            return at == null
                    ? ActionResult.success(end.get(), MessageKey.of("minimotd.result.end-unknown"))
                    : ActionResult.success(end.get(), MessageKey.of("minimotd.result.end"),
                            words.moment(at, now), words.remaining(Duration.between(now, at)));
        }
    }

    /** {@code /minimotd reload}, with its answer. */
    private static final class Reload implements Action<Void, Void> {

        private final UniversalAdmin platform;
        private final MiniMotd miniMotd;

        Reload(UniversalAdmin platform, MiniMotd miniMotd) {
            this.platform = platform;
            this.miniMotd = miniMotd;
        }

        @Override
        public ActionId id() {
            return RELOAD;
        }

        @Override
        public CompletableFuture<ActionResult<Void>> execute(ActionContext context, Void nothing) {
            return platform.scheduler().supplyOnMainThread(() -> miniMotd.version().isEmpty()
                    ? ActionResult.failure(FailureReason.NOT_FOUND, MessageKey.of("minimotd.error.not-running"))
                    : result(miniMotd.reload()));
        }
    }

    /** MiniMOTD says what went wrong only in words. */
    static ActionResult<Void> result(List<String> said) {
        boolean done = !said.isEmpty() && said.stream().noneMatch(line -> line.toLowerCase(Locale.ROOT).contains("fail"));
        return done
                ? ActionResult.success(null, MessageKey.of("minimotd.result.reload"))
                : ActionResult.failure(FailureReason.INTERNAL_ERROR, MessageKey.of("minimotd.error.reload"),
                        said.isEmpty() ? "-" : String.join(" ", said));
    }
}
