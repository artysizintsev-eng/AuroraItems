
package ru.aurora.items;

import java.util.Locale;
import ru.aurora.items.Extras;
import ru.aurora.items.WorkshopOptions;

final class LegacyListeners {
    LegacyListeners() {
    }

    static boolean migrate(Extras e) {
        boolean changed = false;
        for (Extras.Trigger trigger : Extras.Trigger.values()) {
            Extras.Ability old = e.abilities.get((Object)trigger);
            if (old.actions.isEmpty()) continue;
            String id = "legacy_" + trigger.name().toLowerCase(Locale.ROOT);
            int suffix = 2;
            while (LegacyListeners.has(e, id)) {
                id = "legacy_" + trigger.name().toLowerCase(Locale.ROOT) + "_" + suffix++;
            }
            WorkshopOptions.Rule rule = new WorkshopOptions.Rule(id);
            rule.name = "\u0418\u043c\u043f\u043e\u0440\u0442: " + trigger.label;
            rule.enabled = old.enabled;
            rule.cooldown = old.cooldown;
            rule.event = WorkshopOptions.Event.valueOf(trigger.name());
            rule.legacyTrigger = trigger.name();
            for (Extras.Act act : old.actions) {
                WorkshopOptions.Action a = new WorkshopOptions.Action();
                a.uuid = act.uuid();
                a.self = true;
                a.value = act.value();
                a.kind = switch (act.kind()) {
                    default -> throw new MatchException(null, null);
                    case Extras.Kind.EFFECT -> WorkshopOptions.Kind.POTION;
                    case Extras.Kind.PLAYER_COMMAND -> WorkshopOptions.Kind.PLAYER_COMMAND;
                    case Extras.Kind.CONSOLE_COMMAND -> WorkshopOptions.Kind.CONSOLE_COMMAND;
                    case Extras.Kind.SOUND -> WorkshopOptions.Kind.SOUND;
                    case Extras.Kind.PARTICLE -> WorkshopOptions.Kind.PARTICLE;
                    case Extras.Kind.STRUCTURE -> WorkshopOptions.Kind.STRUCTURE;
                };
                rule.actions.add(a);
            }
            e.workshop.rules.add(rule);
            old.actions.clear();
            changed = true;
        }
        e.workshop.validate();
        return changed;
    }

    private static boolean has(Extras e, String id) {
        return e.workshop.rules.stream().anyMatch(r -> r.id.equals(id));
    }
}

