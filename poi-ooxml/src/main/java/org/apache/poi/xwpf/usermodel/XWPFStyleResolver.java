/* ====================================================================
   Licensed to the Apache Software Foundation (ASF) under one or more
   contributor license agreements.  See the NOTICE file distributed with
   this work for additional information regarding copyright ownership.
   The ASF licenses this file to You under the Apache License, Version 2.0
   (the "License"); you may not use this file except in compliance with
   the License.  You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.
==================================================================== */
package org.apache.poi.xwpf.usermodel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.xml.namespace.QName;

import org.apache.poi.ooxml.util.POIXMLUnits;
import org.apache.poi.util.Internal;
import org.apache.xmlbeans.XmlCursor;
import org.apache.xmlbeans.XmlObject;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTDocDefaults;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTOnOff;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTRPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTStyle;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STStyleType;

/**
 * Works out the formatting that applies to a run or a paragraph: what the document defaults,
 * the styles and the run or paragraph itself say, taken together (ECMA-376 Part 1, 17.7.2).
 * <p>
 * The properties are applied in this order, a later one replacing an earlier one:
 * <ol>
 * <li>the document defaults</li>
 * <li>the style of the table, if the paragraph is in a table</li>
 * <li>the paragraph style</li>
 * <li>the character style, for a run</li>
 * <li>the properties of the run or the paragraph itself</li>
 * </ol>
 * A style has the properties of the style it is based on, where it has not its own. Where a
 * paragraph or a table names no style, the default style of its kind applies.
 * <p>
 * Not taken into account: the conditional formats of a table style (first row, banded rows
 * and so on), the properties that a numbering level gives the paragraphs of a list, and the
 * exception of [MS-DOCX] for the font size of a table style.
 */
@Internal
final class XWPFStyleResolver {
    private static final String NS = CTRPr.type.getName().getNamespaceURI();

    /**
     * The properties that are toggles: in styles they are not replaced from level to level
     * but combined (ECMA-376 Part 1, 17.7.3)
     */
    private static final List<String> TOGGLES = List.of("b", "bCs", "i", "iCs", "caps", "smallCaps",
            "strike", "dstrike", "outline", "shadow", "emboss", "imprint", "vanish");

    /** not formatting of the run or paragraph, or not inherited */
    private static final Set<String> SKIPPED = Set.of("rPrChange", "pPrChange", "sectPr", "rPr");

    /** the style that a run or paragraph names, which the properties of a style do not give */
    private static final Set<String> NOT_FROM_STYLES = Set.of("rStyle", "pStyle");

    /** elements of which each attribute is a property of its own */
    private static final Set<String> BY_ATTRIBUTE = Set.of("rFonts", "lang", "ind", "spacing");

    /** elements of which each child is a property of its own */
    private static final Set<String> BY_CHILD = Set.of("pBdr", "numPr");

    /** attributes that say the same thing in another way, of which the one set last counts */
    private static final Map<String, String> ALTERNATIVES = Map.ofEntries(
            Map.entry("ascii", "asciiTheme"), Map.entry("asciiTheme", "ascii"),
            Map.entry("hAnsi", "hAnsiTheme"), Map.entry("hAnsiTheme", "hAnsi"),
            Map.entry("eastAsia", "eastAsiaTheme"), Map.entry("eastAsiaTheme", "eastAsia"),
            Map.entry("cs", "cstheme"), Map.entry("cstheme", "cs"),
            Map.entry("left", "start"), Map.entry("start", "left"),
            Map.entry("right", "end"), Map.entry("end", "right"),
            Map.entry("leftChars", "startChars"), Map.entry("startChars", "leftChars"),
            Map.entry("rightChars", "endChars"), Map.entry("endChars", "rightChars"),
            Map.entry("hanging", "firstLine"), Map.entry("firstLine", "hanging"),
            Map.entry("hangingChars", "firstLineChars"), Map.entry("firstLineChars", "hangingChars"));

    /** a chain of styles longer than this has gone wrong */
    private static final int MAX_DEPTH = 100;

    private XWPFStyleResolver() {
    }

    /**
     * @return the run properties that apply to a run, as a new object that is not part of
     *         the document
     */
    static CTRPr runProperties(XWPFRun run) {
        XWPFDocument doc = run.getDocument();
        XWPFStyles styles = doc == null ? null : doc.getStyles();
        XWPFParagraph paragraph = run.getParagraph();
        CTRPr direct = run.getCTR().isSetRPr() ? run.getCTR().getRPr() : null;
        String characterStyle = run.getStyle();

        List<List<CTStyle>> levels = new ArrayList<>();
        levels.add(chain(styles, paragraph == null ? null : tableStyle(paragraph), STStyleType.TABLE));
        levels.add(chain(styles, paragraph == null ? null : paragraph.getStyleID(), STStyleType.PARAGRAPH));
        levels.add(chain(styles, characterStyle == null || characterStyle.isEmpty() ? null : characterStyle,
                STStyleType.CHARACTER));
        return runProperties(styles, levels, direct);
    }

    /**
     * @return the run properties that a style gives, with those of the styles it is based on
     *         and the document defaults
     */
    static CTRPr runProperties(XWPFStyle style) {
        return runProperties(style.getStyles(), List.of(chain(style)), null);
    }

    private static CTRPr runProperties(XWPFStyles styles, List<List<CTStyle>> levels, CTRPr direct) {
        CTRPr defaults = runDefaults(styles);
        CTRPr result = CTRPr.Factory.newInstance();
        merge(result, defaults, true);

        // the toggles of the levels of styles: on, if on at an odd number of levels
        Set<String> on = new HashSet<>();
        for (List<CTStyle> level : levels) {
            // of the styles of one level, the value of the style nearest to the run counts
            CTRPr ofLevel = CTRPr.Factory.newInstance();
            for (CTStyle style : level) {
                if (style.isSetRPr()) {
                    merge(ofLevel, style.getRPr(), true);
                }
            }
            for (String toggle : TOGGLES) {
                if (Boolean.TRUE.equals(onOff(ofLevel, toggle))) {
                    if (!on.remove(toggle)) {
                        on.add(toggle);
                    }
                }
            }
            merge(result, ofLevel, true);
        }
        for (String toggle : TOGGLES) {
            // what is on in the document defaults stays on, whatever the styles say
            boolean value = on.contains(toggle) || Boolean.TRUE.equals(onOff(defaults, toggle));
            remove(result, new QName(NS, toggle));
            if (value) {
                try (XmlCursor cursor = result.newCursor()) {
                    cursor.toEndToken();
                    cursor.insertElement(new QName(NS, toggle, "w"));
                }
            }
        }
        // what the run itself says is as it says, for toggles too
        merge(result, direct, false);
        return result;
    }

    /**
     * @return the paragraph properties that apply to a paragraph, as a new object that is not
     *         part of the document
     */
    static CTPPr paragraphProperties(XWPFParagraph paragraph) {
        XWPFDocument doc = paragraph.getDocument();
        XWPFStyles styles = doc == null ? null : doc.getStyles();
        List<CTStyle> all = new ArrayList<>(chain(styles, tableStyle(paragraph), STStyleType.TABLE));
        all.addAll(chain(styles, paragraph.getStyleID(), STStyleType.PARAGRAPH));
        CTPPr direct = paragraph.getCTP().isSetPPr() ? paragraph.getCTP().getPPr() : null;
        return paragraphProperties(styles, all, direct);
    }

    /**
     * @return the paragraph properties that a style gives, with those of the styles it is
     *         based on and the document defaults
     */
    static CTPPr paragraphProperties(XWPFStyle style) {
        return paragraphProperties(style.getStyles(), chain(style), null);
    }

    private static CTPPr paragraphProperties(XWPFStyles styles, List<CTStyle> chain, CTPPr direct) {
        CTPPr result = CTPPr.Factory.newInstance();
        CTDocDefaults defaults = docDefaults(styles);
        if (defaults != null && defaults.isSetPPrDefault() && defaults.getPPrDefault().isSetPPr()) {
            merge(result, defaults.getPPrDefault().getPPr(), true);
        }
        for (CTStyle style : chain) {
            if (style.isSetPPr()) {
                merge(result, style.getPPr(), true);
            }
        }
        merge(result, direct, false);
        return result;
    }

    private static CTDocDefaults docDefaults(XWPFStyles styles) {
        return styles == null || styles.getCtStyles() == null || !styles.getCtStyles().isSetDocDefaults()
                ? null : styles.getCtStyles().getDocDefaults();
    }

    private static CTRPr runDefaults(XWPFStyles styles) {
        CTDocDefaults defaults = docDefaults(styles);
        return defaults != null && defaults.isSetRPrDefault() && defaults.getRPrDefault().isSetRPr()
                ? defaults.getRPrDefault().getRPr() : null;
    }

    /**
     * @return the id of the style of the table that a paragraph is in, {@code null} if it is
     *         in none or the table names no style
     */
    private static String tableStyle(XWPFParagraph paragraph) {
        if (paragraph.getBody() instanceof XWPFTableCell cell && cell.getTableRow() != null
                && cell.getTableRow().getTable() != null) {
            String id = cell.getTableRow().getTable().getStyleID();
            // a table without a style has the default table style
            return id == null ? "" : id;
        }
        return null;
    }

    /**
     * @param id the id of a style; empty for the default style of the type; {@code null} for
     *        the default style of the type too, except for a table style, where it is for no
     *        table
     * @return the style and the styles it is based on, the one it is based on first
     */
    private static List<CTStyle> chain(XWPFStyles styles, String id, STStyleType.Enum type) {
        if (styles == null || (id == null && type == STStyleType.TABLE)) {
            return Collections.emptyList();
        }
        XWPFStyle style = id == null || id.isEmpty() ? null : styles.getStyle(id);
        if (style == null) {
            // no style is named, or one that is not there: the default one of the type
            for (XWPFStyle each : styles.getStyles()) {
                CTStyle ct = each.getCTStyle();
                if (ct.getType() == type && ct.isSetDefault() && POIXMLUnits.parseOnOff(ct.xgetDefault())) {
                    style = each;
                    break;
                }
            }
        }
        return style == null ? Collections.emptyList() : chain(style);
    }

    private static List<CTStyle> chain(XWPFStyle style) {
        List<CTStyle> chain = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        XWPFStyles styles = style.getStyles();
        for (XWPFStyle each = style; each != null && chain.size() < MAX_DEPTH;) {
            chain.add(0, each.getCTStyle());
            String basedOn = each.getBasisStyleID();
            // a style that is based on itself, by whatever way, ends the chain
            if (styles == null || basedOn == null || !seen.add(basedOn)
                    || basedOn.equals(style.getStyleId())) {
                break;
            }
            each = styles.getStyle(basedOn);
        }
        return chain;
    }

    /**
     * @return whether a toggle is on in run properties, {@code null} if they do not say
     */
    private static Boolean onOff(CTRPr rPr, String name) {
        if (rPr == null) {
            return null;
        }
        try (XmlCursor cursor = rPr.newCursor()) {
            if (!cursor.toChild(new QName(NS, name))) {
                return null;
            }
            XmlObject object = cursor.getObject();
            if (object instanceof CTOnOff onOff) {
                return !onOff.isSetVal() || POIXMLUnits.parseOnOff(onOff);
            }
            String val = cursor.getAttributeText(new QName(NS, "val"));
            return val == null || val.equals("1") || val.equals("true") || val.equals("on");
        }
    }

    private static void remove(XmlObject target, QName name) {
        for (int i = 0; i < MAX_DEPTH; i++) {
            try (XmlCursor cursor = target.newCursor()) {
                if (!cursor.toChild(name)) {
                    return;
                }
                cursor.removeXml();
            }
        }
    }

    /**
     * Puts the properties of one set over those of another: each element of the source takes
     * the place of the element of that name of the target, except where the attributes or the
     * children of an element are properties of their own.
     *
     * @param fromStyle whether the source is of a style or of the document defaults, not of
     *        the run or paragraph itself
     */
    private static void merge(XmlObject target, XmlObject source, boolean fromStyle) {
        if (source == null) {
            return;
        }
        try (XmlCursor src = source.newCursor()) {
            for (boolean more = src.toFirstChild(); more; more = src.toNextSibling()) {
                QName name = src.getName();
                String local = name.getLocalPart();
                if (!NS.equals(name.getNamespaceURI())) {
                    // of an extension, such as w14: as a whole
                    replace(target, name, src);
                    continue;
                }
                if (SKIPPED.contains(local) || (fromStyle && NOT_FROM_STYLES.contains(local))) {
                    continue;
                }
                boolean merged = false;
                try (XmlCursor dst = target.newCursor()) {
                    if (dst.toChild(name)) {
                        if (BY_ATTRIBUTE.contains(local)) {
                            mergeAttributes(dst, src);
                            merged = true;
                        } else if (BY_CHILD.contains(local)) {
                            merge(dst.getObject(), src.getObject(), fromStyle);
                            merged = true;
                        } else if ("tabs".equals(local)) {
                            mergeTabs(dst.getObject(), src.getObject());
                            merged = true;
                        }
                    }
                }
                if (!merged) {
                    replace(target, name, src);
                }
            }
        }
    }

    /**
     * Puts a copy of the element of the source where the target has its element of that name,
     * or at the end if it has none
     */
    private static void replace(XmlObject target, QName name, XmlCursor src) {
        boolean replaced = false;
        try (XmlCursor dst = target.newCursor()) {
            if (dst.toChild(name)) {
                // the copy is put before the element, which the cursor stays at
                src.copyXml(dst);
                dst.removeXml();
                replaced = true;
            }
        }
        if (replaced) {
            // what the target had more of that name: all but the copy, which is the first
            for (int i = 0; i < MAX_DEPTH; i++) {
                try (XmlCursor dst = target.newCursor()) {
                    if (!dst.toChild(name, 1)) {
                        break;
                    }
                    dst.removeXml();
                }
            }
        } else {
            append(target, src);
        }
    }

    private static void append(XmlObject target, XmlCursor src) {
        try (XmlCursor end = target.newCursor()) {
            end.toEndToken();
            src.copyXml(end);
        }
    }

    private static void mergeAttributes(XmlCursor dst, XmlCursor src) {
        List<QName> names = new ArrayList<>();
        src.push();
        for (boolean more = src.toFirstAttribute(); more; more = src.toNextAttribute()) {
            names.add(src.getName());
            dst.setAttributeText(src.getName(), src.getTextValue());
        }
        src.pop();
        for (QName name : names) {
            String alternative = ALTERNATIVES.get(name.getLocalPart());
            if (alternative != null) {
                QName other = new QName(name.getNamespaceURI(), alternative);
                if (!names.contains(other)) {
                    dst.removeAttribute(other);
                }
            }
        }
    }

    /**
     * The tab stops of the source are added to those of the target: one at the position of
     * another takes its place, and one that clears a position takes the tab stop away.
     */
    private static void mergeTabs(XmlObject target, XmlObject source) {
        QName pos = new QName(NS, "pos");
        QName val = new QName(NS, "val");
        try (XmlCursor src = source.newCursor()) {
            for (boolean more = src.toFirstChild(); more; more = src.toNextSibling()) {
                String position = src.getAttributeText(pos);
                for (int i = 0; i < MAX_DEPTH && position != null; i++) {
                    boolean removed = false;
                    try (XmlCursor dst = target.newCursor()) {
                        for (boolean has = dst.toFirstChild(); has; has = dst.toNextSibling()) {
                            if (position.equals(dst.getAttributeText(pos))) {
                                dst.removeXml();
                                removed = true;
                                break;
                            }
                        }
                    }
                    if (!removed) {
                        break;
                    }
                }
                if (!"clear".equals(src.getAttributeText(val))) {
                    append(target, src);
                }
            }
        }
    }
}
