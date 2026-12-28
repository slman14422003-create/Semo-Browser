package com.nova.browser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.Test;

public class ExtensionAssetsTest {
    private static final String[] BANNED = {
        "window.__nova", "window.__nv", "__semoCfg", ".__nvl", ".__nvc", ".__nvr", ".__nv ", ".__nv=", ".__nbp", ".__nbw"
    };

    private static Path assets() {
        Path p = Paths.get("src/main/assets");
        if (!Files.isDirectory(p)) p = Paths.get("app/src/main/assets");
        return p;
    }

    private static List<Path> scripts() throws IOException {
        try (Stream<Path> s = Files.walk(assets())) {
            return s.filter(f -> f.toString().endsWith(".js")).collect(Collectors.toList());
        }
    }

    @Test
    public void assetsFound() throws IOException {
        assertTrue(Files.isDirectory(assets()));
        assertTrue(scripts().size() > 10);
    }

    @Test
    public void noGlobalsOrElementMarkersInAssets() throws IOException {
        List<String> hits = new ArrayList<>();
        for (Path f : scripts()) {
            String text = new String(Files.readAllBytes(f), StandardCharsets.UTF_8);
            for (String b : BANNED) if (text.contains(b)) hits.add(f.getFileName() + " contains " + b);
        }
        assertEquals(hits.toString(), 0, hits.size());
    }

    @Test
    public void noConfigScriptsRemain() throws IOException {
        File dir = assets().resolve("extensions/semo").toFile();
        String[] names = dir.list();
        assertTrue(names != null);
        for (String n : names) assertFalse(n, n.startsWith("cfg-"));
        assertFalse(Arrays.asList(names).contains("main-smooth.js"));
        assertFalse(Arrays.asList(names).contains("main-extras.js"));
    }

    private static String read(Path p) throws IOException {
        return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
    }

    @Test
    public void adRulesCoverTheBlocklist() throws IOException {
        Path list = Paths.get("../tools/src/blocklist.txt");
        if (!Files.isRegularFile(list)) list = Paths.get("tools/src/blocklist.txt");
        String rules = read(assets().resolve("extensions/semo/rules-ads.json"));
        java.util.Set<String> ruled = new java.util.HashSet<>();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"requestDomains\":\\[([^\\]]*)\\]").matcher(rules);
        while (m.find()) for (String d : m.group(1).split(",")) ruled.add(d.replace("\"", ""));
        java.util.Set<String> listed = new java.util.HashSet<>();
        for (String l : read(list).split("\n")) {
            String d = l.trim().toLowerCase(java.util.Locale.ROOT);
            if (!d.isEmpty() && !d.startsWith("#")) listed.add(d);
        }
        assertEquals(listed, ruled);
        assertTrue(rules.contains("\"domainType\":\"thirdParty\""));
    }

    @Test
    public void manifestUsesDeclarativeRules() throws IOException {
        String manifest = read(assets().resolve("extensions/semo/manifest.json"));
        assertTrue(manifest.contains("\"declarativeNetRequest\""));
        assertTrue(manifest.contains("\"rules-ads.json\""));
        assertFalse(manifest.contains("webRequest"));
    }

    @Test
    public void everyFlagHasItsOwnScript() {
        File dir = assets().resolve("extensions/semo").toFile();
        for (String n : new String[] {"fit", "lazy", "boost", "pop", "heavy", "zoom", "copy", "draft"}) {
            assertTrue(n, new File(dir, "main-" + n + ".js").isFile());
        }
    }
}
