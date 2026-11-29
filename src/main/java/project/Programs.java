package project;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds the test programs and the probe ids declared in each one. */
public final class Programs {
    public static final Path SOURCE_DIR = Paths.get("src/main/java/programs");
    private static final Pattern PROBE = Pattern.compile("Probe\\.observe\\(\\s*\"([^\"]+)\"");

    private Programs() {
    }

    /** Program class names (e.g. "SL01"), sorted. */
    public static List<String> list() throws IOException {
        List<String> names = new ArrayList<>();
        try (DirectoryStream<Path> dir = Files.newDirectoryStream(SOURCE_DIR, "*.java")) {
            for (Path p : dir) {
                String file = p.getFileName().toString();
                names.add(file.substring(0, file.length() - ".java".length()));
            }
        }
        Collections.sort(names);
        return names;
    }

    /** Probe ids in the order they appear in the source. */
    public static List<String> probeIds(String program) throws IOException {
        String src = new String(Files.readAllBytes(SOURCE_DIR.resolve(program + ".java")), StandardCharsets.UTF_8);
        List<String> ids = new ArrayList<>();
        Matcher m = PROBE.matcher(src);
        while (m.find()) {
            if (!ids.contains(m.group(1))) {
                ids.add(m.group(1));
            }
        }
        return ids;
    }

    /** Difficulty group, from the two-letter prefix of the program name. */
    public static String group(String program) {
        switch (program.substring(0, 2)) {
            case "SL": return "straight-line";
            case "BR": return "branches";
            case "LP": return "loops";
            case "FN": return "calls";
            case "AL": return "fields-aliasing";
            default: return "other";
        }
    }
}
