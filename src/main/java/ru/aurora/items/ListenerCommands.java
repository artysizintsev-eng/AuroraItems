
package ru.aurora.items;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import ru.aurora.items.ActionVariables;
import ru.aurora.items.WorkshopOptions;

final class ListenerCommands {
    private static final Pattern LINE = Pattern.compile("^\\[([A-Z][A-Z0-9_]*)(?::(SELF|TARGET))?\\]\\s+(.+)$", 32);
    static final Map<String, WorkshopOptions.Kind> TAGS = new LinkedHashMap<String, WorkshopOptions.Kind>();

    ListenerCommands() {
    }

    static String tag(WorkshopOptions.Kind k) {
        return switch (k) {
            case WorkshopOptions.Kind.PLAYER_COMMAND -> "PLAYER";
            case WorkshopOptions.Kind.CONSOLE_COMMAND -> "CONSOLE";
            default -> k.name();
        };
    }

    static WorkshopOptions.Action parse(String line) {
        String value;
        if (line == null || line.length() > 560 || line.indexOf(10) >= 0 || line.indexOf(13) >= 0) {
            throw WorkshopOptions.error("\u041a\u043e\u043c\u0430\u043d\u0434\u0430: \u043e\u0434\u043d\u0430 \u0441\u0442\u0440\u043e\u043a\u0430, \u0434\u043e 560 \u0441\u0438\u043c\u0432\u043e\u043b\u043e\u0432");
        }
        Matcher m = LINE.matcher(line.trim());
        if (!m.matches()) {
            throw WorkshopOptions.error("\u0424\u043e\u0440\u043c\u0430\u0442: [MESSAGE] {\u041f\u0440\u0438\u0432\u0435\u0442, [PLAYER]!}");
        }
        String name = m.group(1);
        WorkshopOptions.Kind kind = TAGS.get(name);
        if (kind == null) {
            if (name.equals("PLAYER_COMMAND")) {
                kind = WorkshopOptions.Kind.PLAYER_COMMAND;
            } else if (name.equals("CONSOLE_COMMAND")) {
                kind = WorkshopOptions.Kind.CONSOLE_COMMAND;
            } else {
                throw WorkshopOptions.error("\u041d\u0435\u0438\u0437\u0432\u0435\u0441\u0442\u043d\u044b\u0439 \u043a\u043b\u0430\u0441\u0441 \u0441\u043b\u0443\u0448\u0430\u0442\u0435\u043b\u044f: " + name);
            }
        }
        if ((value = m.group(3).trim()).startsWith("{")) {
            if (!value.endsWith("}")) {
                throw WorkshopOptions.error("\u041d\u0435 \u0437\u0430\u043a\u0440\u044b\u0442\u0430 \u0441\u043a\u043e\u0431\u043a\u0430 \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u044f }");
            }
            value = value.substring(1, value.length() - 1);
        }
        WorkshopOptions.Action a = new WorkshopOptions.Action();
        a.kind = kind;
        a.self = !"TARGET".equals(m.group(2));
        a.value = value;
        if (value.isBlank() && ListenerCommands.noParameters(kind)) {
            value = "-";
        }
        a.value = value;
        if (value.isBlank() || value.length() > 512) {
            throw WorkshopOptions.error("\u0414\u0435\u0439\u0441\u0442\u0432\u0438\u0435: 1..512 \u0441\u0438\u043c\u0432\u043e\u043b\u043e\u0432");
        }
        ActionVariables.validate(value);
        return a;
    }

    static boolean noParameters(WorkshopOptions.Kind k) {
        return k == WorkshopOptions.Kind.EXTINGUISH || k == WorkshopOptions.Kind.CLEAR_EFFECTS || k == WorkshopOptions.Kind.REPAIR || k == WorkshopOptions.Kind.CLOSE_INVENTORY || k == WorkshopOptions.Kind.LIGHTNING_EFFECT;
    }

    static boolean usesRecipient(WorkshopOptions.Kind k) {
        return k != WorkshopOptions.Kind.PARTICLE_RING && k != WorkshopOptions.Kind.TAKE && k != WorkshopOptions.Kind.PLAYER_COMMAND && k != WorkshopOptions.Kind.CONSOLE_COMMAND && k != WorkshopOptions.Kind.MESSAGE_ALL && k != WorkshopOptions.Kind.ACTIONBAR_ALL && k != WorkshopOptions.Kind.TITLE_ALL && k != WorkshopOptions.Kind.SOUND_ALL;
    }

    static String format(WorkshopOptions.Action a) {
        return "[" + ListenerCommands.tag(a.kind) + (a.self ? "" : ":TARGET") + "] {" + a.value + "}";
    }

    static List<WorkshopOptions.Action> batch(String line) {
        if (line == null || line.length() > 18000) {
            throw WorkshopOptions.error("\u0421\u043b\u0438\u0448\u043a\u043e\u043c \u0434\u043b\u0438\u043d\u043d\u044b\u0439 \u0441\u043f\u0438\u0441\u043e\u043a \u043a\u043e\u043c\u0430\u043d\u0434");
        }
        String[] lines = line.split("\\s+;;\\s+", -1);
        if (lines.length > 32) {
            throw WorkshopOptions.error("\u041d\u0435 \u0431\u043e\u043b\u0435\u0435 32 \u043a\u043e\u043c\u0430\u043d\u0434");
        }
        ArrayList<WorkshopOptions.Action> actions = new ArrayList<WorkshopOptions.Action>();
        for (String value : lines) {
            actions.add(ListenerCommands.parse(value));
        }
        return actions;
    }

    static {
        for (WorkshopOptions.Kind k : WorkshopOptions.Kind.values()) {
            TAGS.put(ListenerCommands.tag(k), k);
        }
    }
}

