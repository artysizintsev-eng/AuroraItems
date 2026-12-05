
package ru.aurora.items;

import ru.aurora.items.AuroraItems;
import ru.aurora.items.TemporaryStructures;
import ru.aurora.items.WorkshopOptions;

final class StructureSettings {
    StructureSettings() {
    }

    static String normalize(String value) {
        String raw = value.trim();
        WorkshopOptions.Action test = new WorkshopOptions.Action();
        test.kind = WorkshopOptions.Kind.STRUCTURE;
        test.value = raw;
        WorkshopOptions.validateAction(test, new WorkshopOptions.Rule("structure"));
        if (raw.contains("[") || raw.contains("{")) {
            return raw;
        }
        return TemporaryStructures.Spec.parse(raw).line();
    }

    static String checked(AuroraItems plugin, String value) {
        String normalized = StructureSettings.normalize(value);
        try {
            plugin.structures.validateSelection(normalized);
        }
        catch (Exception ex) {
            throw WorkshopOptions.error("\u0421\u0445\u0435\u043c\u0430 \u043d\u0435 \u0441\u043e\u0445\u0440\u0430\u043d\u0435\u043d\u0430: " + ex.getMessage());
        }
        return normalized;
    }
}

