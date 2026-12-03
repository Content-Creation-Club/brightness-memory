/*
 * Copyright (C) 2026 YorokobiMaster
 * SPDX-License-Identifier: Apache-2.0
 */
package me.sandai.display.memory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;

/** A malformed per-display override disables the policy rather than loading another calibration. */
final class BrightnessMemoryConfigLoader {
    static BrightnessMemoryConfig load(Path dir, String id, float floor, float ceiling) {
        Path path = dir.resolve("brightness_memory.xml");
        if (id != null && id.matches("[A-Za-z0-9:._-]+")) {
            Path panel = dir.resolve("brightness_memory_" + id + ".xml");
            if (!Files.notExists(panel)) path = panel;
        }
        try (var input = Files.newInputStream(path)) {
            var factory = DocumentBuilderFactory.newInstance();
            factory.setExpandEntityReferences(false);
            var parser = factory.newDocumentBuilder();
            parser.setEntityResolver((publicId, systemId) -> {
                throw new SAXException("External entities are not allowed");
            });
            var doc = parser.parse(input);
            Element root = doc.getDocumentElement();
            attrs(root, "version");
            if (doc.getDoctype() != null || !"brightnessMemory".equals(root.getTagName())
                    || !"1".equals(root.getAttribute("version"))) {
                throw new IllegalArgumentException("Expected brightnessMemory version 1");
            }
            float[] bands = {30, 300}, lux = {}, min = {}, max = {};
            int taper = 4;
            long shortOff = 360000, longOff = 1800000;
            float delta = 20;
            var seen = new HashSet<String>();
            for (Node n = root.getFirstChild(); n != null; n = n.getNextSibling()) {
                if (whitespaceOrComment(n)) continue;
                if (!(n instanceof Element e) || !seen.add(e.getTagName())) {
                    throw new IllegalArgumentException("Unexpected child " + n.getNodeName());
                }
                for (Node child = e.getFirstChild(); child != null; child = child.getNextSibling()) {
                    if (!whitespaceOrComment(child)) {
                        throw new IllegalArgumentException("Expected empty " + e.getTagName());
                    }
                }
                switch (e.getTagName()) {
                    case "edit" -> {
                        attrs(e, "boundariesLux", "taperKnots");
                        if (e.hasAttribute("boundariesLux")) bands = numbers(e, "boundariesLux");
                        if (e.hasAttribute("taperKnots")) {
                            taper = Integer.parseInt(e.getAttribute("taperKnots"));
                        }
                    }
                    case "wake" -> {
                        attrs(e, "shortOffMs", "longOffMs", "wakeLuxDelta");
                        if (e.hasAttribute("shortOffMs")) {
                            shortOff = Long.parseLong(e.getAttribute("shortOffMs"));
                        }
                        if (e.hasAttribute("longOffMs")) {
                            longOff = Long.parseLong(e.getAttribute("longOffMs"));
                        }
                        if (e.hasAttribute("wakeLuxDelta")) {
                            delta = Float.parseFloat(e.getAttribute("wakeLuxDelta"));
                        }
                    }
                    case "envelope" -> {
                        attrs(e, "lux", "minNits", "maxNits");
                        lux = numbers(e, "lux");
                        max = numbers(e, "maxNits");
                        min = e.hasAttribute("minNits") ? numbers(e, "minNits") : new float[lux.length];
                    }
                    default -> throw new IllegalArgumentException("Unknown " + e.getTagName());
                }
            }
            return new BrightnessMemoryConfig(bands, taper, shortOff, longOff, delta, floor,
                    ceiling, lux, min, max);
        } catch (Exception e) {
            throw new IllegalArgumentException("Cannot load " + path, e);
        }
    }

    private static boolean whitespaceOrComment(Node n) {
        return n.getNodeType() == Node.COMMENT_NODE || (n.getNodeType() == Node.TEXT_NODE
                && n.getNodeValue().trim().isEmpty());
    }
    private static void attrs(Element e, String... allowed) {
        var names = Set.of(allowed);
        for (int i = 0; i < e.getAttributes().getLength(); i++) {
            String key = e.getAttributes().item(i).getNodeName();
            if (!names.contains(key)) throw new IllegalArgumentException(e.getTagName() + "@" + key);
        }
    }
    private static float[] numbers(Element e, String key) {
        String[] parts = e.getAttribute(key).split(",", -1);
        float[] a = new float[parts.length];
        for (int i = 0; i < a.length; i++) a[i] = Float.parseFloat(parts[i].trim());
        return a;
    }
}
