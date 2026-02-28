package ag2583.sz684.clm357.amh445.bonix.ast;

import ag2583.sz684.clm357.amh445.util.maybe.Maybes;
import java.lang.reflect.RecordComponent;
import java.util.List;

/// JSON serializer for the AST So that we can use JSON graph serialization tools
public class AstJsonSerializer {

    public static String serialize(Object obj) {
        StringBuilder sb = new StringBuilder();
        serialize(obj, sb, 0);
        return sb.toString();
    }

    private static void serialize(Object obj, StringBuilder sb, int indent) {
        if (obj == null) {
            sb.append("null");
            return;
        }

        // Check Maybe types BEFORE Record and Collection
        if (obj instanceof Maybes.None<?>) {
            sb.append("null");
            return;
        }
        if (obj instanceof Maybes.Some<?>(Object value)) {
            serialize(value, sb, indent);
            return;
        }

        if (obj instanceof String s) {
            sb.append('"');
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                switch (c) {
                    case '"' -> sb.append("\\\"");
                    case '\\' -> sb.append("\\\\");
                    case '\n' -> sb.append("\\n");
                    case '\r' -> sb.append("\\r");
                    case '\t' -> sb.append("\\t");
                    default -> sb.append(c);
                }
            }
            sb.append('"');
            return;
        }

        if (obj instanceof Number || obj instanceof Boolean) {
            sb.append(obj);
            return;
        }

        if (obj instanceof Enum<?> e) {
            sb.append('"').append(e.name()).append('"');
            return;
        }

        if (obj instanceof List<?> list) {
            if (list.isEmpty()) {
                sb.append("[]");
                return;
            }
            sb.append("[\n");
            for (int i = 0; i < list.size(); i++) {
                indent(sb, indent + 1);
                serialize(list.get(i), sb, indent + 1);
                if (i < list.size() - 1) {
                    sb.append(',');
                }
                sb.append('\n');
            }
            indent(sb, indent);
            sb.append(']');
            return;
        }

        if (obj.getClass().isRecord()) {
            RecordComponent[] components = obj.getClass().getRecordComponents();
            sb.append("{\n");
            indent(sb, indent + 1);
            sb.append("\"_type\": \"").append(obj.getClass().getSimpleName()).append('"');
            for (RecordComponent comp : components) {
                sb.append(",\n");
                indent(sb, indent + 1);
                sb.append('"').append(comp.getName()).append("\": ");
                try {
                    Object value = comp.getAccessor().invoke(obj);
                    serialize(value, sb, indent + 1);
                } catch (ReflectiveOperationException e) {
                    sb.append("\"<error>\"");
                }
            }
            sb.append('\n');
            indent(sb, indent);
            sb.append('}');
            return;
        }

        // Fallback
        sb.append('"').append(obj).append('"');
    }

    private static void indent(StringBuilder sb, int level) {
        sb.append("  ".repeat(level));
    }
}
