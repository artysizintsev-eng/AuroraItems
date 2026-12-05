
package ru.aurora.items;

import java.io.DataInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

final class SchematicFile {
    SchematicFile() {
    }

    static Shape read(Path file) throws IOException {
        if (Files.size(file) > 0x400000L) {
            throw new IOException("\u0421\u0445\u0435\u043c\u0430\u0442\u0438\u043a\u0430 \u0431\u043e\u043b\u044c\u0448\u0435 4 \u041c\u0438\u0411");
        }
        try (DataInputStream in = new DataInputStream(new LimitedInput(new GZIPInputStream(Files.newInputStream(file, new OpenOption[0]))));){
            int version;
            if (in.readUnsignedByte() != 10) {
                throw new IOException("\u041a\u043e\u0440\u0435\u043d\u044c NBT \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c compound");
            }
            in.readUTF();
            Map<String, Object> root = SchematicFile.compound(in, 0);
            Object object = root.get("Schematic");
            if (object instanceof Map) {
                Map nested = (Map)object;
                root = SchematicFile.stringMap(nested);
            }
            if ((version = SchematicFile.number(root, "Version")) != 2 && version != 3) {
                throw new IOException("\u041f\u043e\u0434\u0434\u0435\u0440\u0436\u0438\u0432\u0430\u044e\u0442\u0441\u044f Sponge .schem v2 \u0438 v3");
            }
            int w = SchematicFile.number(root, "Width");
            int h = SchematicFile.number(root, "Height");
            int l = SchematicFile.number(root, "Length");
            long volume = (long)w * (long)h * (long)l;
            if (w < 1 || h < 1 || l < 1 || w > 64 || h > 64 || l > 64 || volume > 4096L) {
                throw new IOException("\u0420\u0430\u0437\u043c\u0435\u0440: \u0434\u043e 64 \u043f\u043e \u043e\u0441\u0438 \u0438 \u0434\u043e 4096 \u0431\u043b\u043e\u043a\u043e\u0432 \u043e\u0431\u044a\u0451\u043c\u0430");
            }
            Map<String, Object> blocks = version == 3 ? SchematicFile.map(root.get("Blocks")) : root;
            SchematicFile.rejectEntities(root.get("Entities"));
            SchematicFile.rejectEntities(blocks.get("BlockEntities"));
            SchematicFile.rejectEntities(root.get("TileEntities"));
            Map<String, Object> palette = SchematicFile.map(blocks.get("Palette"));
            if (palette.isEmpty() || palette.size() > 4096) {
                throw new IOException("\u041d\u0435\u043a\u043e\u0440\u0440\u0435\u043a\u0442\u043d\u0430\u044f \u043f\u0430\u043b\u0438\u0442\u0440\u0430");
            }
            HashMap<Integer, String> states = new HashMap<Integer, String>();
            for (Map.Entry<String, Object> entry : palette.entrySet()) {
                Number n;
                Object object2 = entry.getValue();
                if (object2 instanceof Number && (n = (Number)object2).intValue() >= 0 && n.intValue() <= 4095 && states.put(n.intValue(), entry.getKey()) == null) continue;
                throw new IOException("\u041d\u0435\u043a\u043e\u0440\u0440\u0435\u043a\u0442\u043d\u044b\u0439 ID \u043f\u0430\u043b\u0438\u0442\u0440\u044b");
            }
            Object raw = blocks.get(version == 3 ? "Data" : "BlockData");
            if (!(raw instanceof byte[])) {
                throw new IOException("\u041d\u0435\u0442 \u0434\u0430\u043d\u043d\u044b\u0445 \u0431\u043b\u043e\u043a\u043e\u0432");
            }
            byte[] data = (byte[])raw;
            String[] result = new String[(int)volume];
            int pos = 0;
            for (int i = 0; i < result.length; ++i) {
                int b;
                int value = 0;
                int shift = 0;
                do {
                    if (pos >= data.length || shift >= 35) {
                        throw new IOException("\u041f\u043e\u0432\u0440\u0435\u0436\u0434\u0451\u043d\u043d\u044b\u0439 VarInt");
                    }
                    b = data[pos++] & 0xFF;
                    if (shift == 28 && (b & 0xF8) != 0) {
                        throw new IOException("\u0421\u043b\u0438\u0448\u043a\u043e\u043c \u0431\u043e\u043b\u044c\u0448\u043e\u0439 VarInt");
                    }
                    value |= (b & 0x7F) << shift;
                    shift += 7;
                } while ((b & 0x80) != 0);
                result[i] = (String)states.get(value);
                if (result[i] != null) continue;
                throw new IOException("\u041d\u0435\u0438\u0437\u0432\u0435\u0441\u0442\u043d\u044b\u0439 ID \u043f\u0430\u043b\u0438\u0442\u0440\u044b: " + value);
            }
            if (pos != data.length) {
                throw new IOException("\u041b\u0438\u0448\u043d\u0438\u0435 \u0434\u0430\u043d\u043d\u044b\u0435 \u0431\u043b\u043e\u043a\u043e\u0432");
            }
            Shape shape = new Shape(w, h, l, result);
            return shape;
        }
    }

    private static void rejectEntities(Object value) throws IOException {
        List list;
        if (!(value == null || value instanceof List && (list = (List)value).isEmpty())) {
            throw new IOException("\u0421\u0445\u0435\u043c\u0430\u0442\u0438\u043a\u0438 \u0441 \u0441\u0443\u0449\u043d\u043e\u0441\u0442\u044f\u043c\u0438/\u0431\u043b\u043e\u043a-\u0441\u0443\u0449\u043d\u043e\u0441\u0442\u044f\u043c\u0438 \u043d\u0435 \u043f\u043e\u0434\u0434\u0435\u0440\u0436\u0438\u0432\u0430\u044e\u0442\u0441\u044f");
        }
    }

    private static int number(Map<String, Object> m, String key) throws IOException {
        Object object = m.get(key);
        if (!(object instanceof Number)) {
            throw new IOException("\u041d\u0435\u0442 \u0447\u0438\u0441\u043b\u0430 " + key);
        }
        Number n = (Number)object;
        return n.intValue();
    }

    private static Map<String, Object> map(Object value) throws IOException {
        if (!(value instanceof Map)) {
            throw new IOException("\u041d\u0435\u0442 compound");
        }
        Map m = (Map)value;
        return SchematicFile.stringMap(m);
    }

    private static Map<String, Object> stringMap(Map<?, ?> m) throws IOException {
        LinkedHashMap<String, Object> result = new LinkedHashMap<String, Object>();
        for (Map.Entry<?, ?> e : m.entrySet()) {
            Object obj = e.getKey();
            if (!(obj instanceof String)) {
                throw new IOException("\u041d\u0435\u043a\u043e\u0440\u0440\u0435\u043a\u0442\u043d\u044b\u0439 \u043a\u043b\u044e\u0447");
            }
            String s = (String)obj;
            result.put(s, e.getValue());
        }
        return result;
    }

    private static Map<String, Object> compound(DataInputStream in, int depth) throws IOException {
        int type;
        if (depth > 32) {
            throw new IOException("\u0421\u043b\u0438\u0448\u043a\u043e\u043c \u0433\u043b\u0443\u0431\u043e\u043a\u0438\u0439 NBT");
        }
        LinkedHashMap<String, Object> m = new LinkedHashMap<String, Object>();
        while ((type = in.readUnsignedByte()) != 0) {
            Object value;
            if (m.size() >= 8192) {
                throw new IOException("\u0421\u043b\u0438\u0448\u043a\u043e\u043c \u043c\u043d\u043e\u0433\u043e NBT \u0442\u0435\u0433\u043e\u0432");
            }
            String key = in.readUTF();
            if (m.put(key, value = SchematicFile.payload(in, type, depth + 1)) == null) continue;
            throw new IOException("\u041f\u043e\u0432\u0442\u043e\u0440\u043d\u044b\u0439 \u043a\u043b\u044e\u0447 NBT");
        }
        return m;
    }

    private static int length(DataInputStream in) throws IOException {
        int n = in.readInt();
        if (n < 0 || n > 0x100000) {
            throw new IOException("\u0421\u043b\u0438\u0448\u043a\u043e\u043c \u0431\u043e\u043b\u044c\u0448\u043e\u0439 \u043c\u0430\u0441\u0441\u0438\u0432 NBT");
        }
        return n;
    }

    private static Object payload(DataInputStream in, int type, int depth) throws IOException {
        if (depth > 32) {
            throw new IOException("\u0421\u043b\u0438\u0448\u043a\u043e\u043c \u0433\u043b\u0443\u0431\u043e\u043a\u0438\u0439 NBT");
        }
        return switch (type) {
            case 1 -> in.readByte();
            case 2 -> in.readShort();
            case 3 -> in.readInt();
            case 4 -> in.readLong();
            case 5 -> Float.valueOf(in.readFloat());
            case 6 -> in.readDouble();
            case 7 -> {
                byte[] a = new byte[SchematicFile.length(in)];
                in.readFully(a);
                yield a;
            }
            case 8 -> in.readUTF();
            case 9 -> {
                int t = in.readUnsignedByte();
                int n = SchematicFile.length(in);
                if (n > 8192) {
                    throw new IOException("\u0421\u043b\u0438\u0448\u043a\u043e\u043c \u0434\u043b\u0438\u043d\u043d\u044b\u0439 NBT \u0441\u043f\u0438\u0441\u043e\u043a");
                }
                ArrayList<Object> a = new ArrayList<Object>();
                for (int i = 0; i < n; ++i) {
                    a.add(SchematicFile.payload(in, t, depth + 1));
                }
                yield a;
            }
            case 10 -> SchematicFile.compound(in, depth + 1);
            case 11 -> {
                int n = SchematicFile.length(in);
                int[] a = new int[n];
                for (int i = 0; i < n; ++i) {
                    a[i] = in.readInt();
                }
                yield a;
            }
            case 12 -> {
                int n = SchematicFile.length(in);
                long[] a = new long[n];
                for (int i = 0; i < n; ++i) {
                    a[i] = in.readLong();
                }
                yield a;
            }
            default -> throw new IOException("\u041d\u0435\u0438\u0437\u0432\u0435\u0441\u0442\u043d\u044b\u0439 \u0442\u0435\u0433 NBT: " + type);
        };
    }

    private static final class LimitedInput
    extends FilterInputStream {
        private int remaining = 0x1000000;

        LimitedInput(InputStream in) {
            super(in);
        }

        private void used(int n) throws IOException {
            if (n > 0 && (this.remaining -= n) < 0) {
                throw new IOException("\u0420\u0430\u0441\u043f\u0430\u043a\u043e\u0432\u0430\u043d\u043d\u044b\u0439 NBT \u0431\u043e\u043b\u044c\u0448\u0435 16 \u041c\u0438\u0411");
            }
        }

        @Override
        public int read() throws IOException {
            int b = this.in.read();
            if (b >= 0) {
                this.used(1);
            }
            return b;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            int n = this.in.read(b, off, Math.min(len, Math.max(1, this.remaining + 1)));
            this.used(n);
            return n;
        }
    }

    record Shape(int width, int height, int length, String[] blocks) {
    }
}

