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

package org.apache.poi.xddf.usermodel.text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

import org.apache.poi.util.Beta;
import org.apache.poi.util.Internal;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextBody;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextCharacterProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextListStyle;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextParagraph;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextParagraphProperties;

@Beta
public class XDDFTextBody {
    private CTTextBody _body;
    private TextContainer _parent;
    private final List<XDDFTextParagraph> _paragraphs = new ArrayList<>();

    public XDDFTextBody(TextContainer parent) {
        this(parent, CTTextBody.Factory.newInstance());
    }

    @Internal
    public XDDFTextBody(TextContainer parent, CTTextBody body) {
        this._parent = parent;
        this._body = body;
    }

    @Internal
    public CTTextBody getXmlObject() {
        return _body;
    }

    public TextContainer getParentShape() {
        return _parent;
    }

    public XDDFTextParagraph initialize() {
        _body.addNewLstStyle();
        _body.addNewBodyPr();
        XDDFBodyProperties bp = getBodyProperties();
        bp.setAnchoring(AnchorType.TOP);
        bp.setRightToLeft(false);
        XDDFTextParagraph p = addNewParagraph();
        p.setTextAlignment(TextAlignment.LEFT);
        p.appendRegularRun("");
        XDDFRunProperties end = p.addAfterLastRunProperties();
        end.setLanguage(Locale.US);
        end.setFontSize(11.0);
        return p;
    }

    /**
     * Initializes the body properties of an empty text body, without touching
     * existing list style or body property elements.
     *
     * @since 6.1.0
     */
    @Internal
    public void initializeProperties() {
        if (!_body.isSetLstStyle()) {
            _body.addNewLstStyle();
        }
        if (_body.getBodyPr() == null) {
            _body.addNewBodyPr();
        }
        XDDFBodyProperties bp = getBodyProperties();
        bp.setAnchoring(AnchorType.TOP);
        bp.setRightToLeft(false);
    }

    /**
     * Initializes an empty text body with the body properties and end paragraph
     * defaults, but without creating an initial text run.
     *
     * @return the first paragraph of the text body
     * @since 6.1.0
     */
    @Internal
    public XDDFTextParagraph initializeEmptyBody() {
        initializeProperties();
        XDDFTextParagraph p = addNewParagraph();
        p.setTextAlignment(TextAlignment.LEFT);
        XDDFRunProperties end = p.addAfterLastRunProperties();
        end.setLanguage(Locale.US);
        end.setFontSize(11.0);
        return p;
    }

    /**
     * Returns the text of all paragraphs. Bulleted paragraphs are prefixed with
     * their bullet character or auto-numbering, indented by their level.
     * Leading and trailing empty paragraphs are trimmed and sequences of
     * multiple line breaks are collapsed into a single line break.
     *
     * @return the text of this body
     * @since 6.1.0
     */
    public String getText() {
        final List<? extends XDDFTextParagraph> all = getParagraphs();
        int start = 0;
        int end = all.size();
        while (start < end && all.get(start).getText().isEmpty()) {
            start++;
        }
        while (end > start && all.get(end - 1).getText().isEmpty()) {
            end--;
        }
        if (start == end) {
            return "";
        }
        final List<XDDFTextParagraph> paragraphs = new ArrayList<>(all.subList(start, end));

        final int MAX_LEVELS = 9;
        final List<Integer> levelCount = new ArrayList<>(MAX_LEVELS);
        for (int k = 0; k < MAX_LEVELS; k++) {
            levelCount.add(0);
        }

        final StringBuilder out = new StringBuilder();
        for (int i = 0; i < paragraphs.size(); i++) {
            if (out.length() > 0) {
                out.append('\n');
            }
            final XDDFTextParagraph p = paragraphs.get(i);
            final String pText = p.getText();
            final XDDFBulletStyle style = p.getDrawingBulletStyle();
            if ((style instanceof XDDFBulletStyleCharacter || style instanceof XDDFBulletStyleAutoNumbered)
                    && !pText.isEmpty()) {
                final int level = Math.min(getBulletLevel(p), MAX_LEVELS - 1);
                if (style instanceof XDDFBulletStyleAutoNumbered) {
                    i = processAutoNumGroup(paragraphs, i, level, levelCount, out);
                } else {
                    // indent appropriately for the level
                    for (int j = 0; j < level; j++) {
                        out.append('\t');
                    }
                    final String character = p.getBulletCharacter();
                    out.append(character != null && !character.isEmpty() ? character + " " : "- ");
                    out.append(pText);
                }
            } else {
                out.append(pText);
                // this paragraph is not a bullet, so reset the count array
                for (int k = 0; k < MAX_LEVELS; k++) {
                    levelCount.set(k, 0);
                }
            }
        }

        // reduce multiple line breaks and trim the remaining ones
        return out.toString().replaceAll("\n{2,}", "\n").replaceAll("^\n+|\n+$", "");
    }

    private static int getBulletLevel(XDDFTextParagraph paragraph) {
        CTTextParagraphProperties pPr = paragraph.getXmlObject().getPPr();
        return pPr != null && pPr.isSetLvl() ? pPr.getLvl() : 0;
    }

    @SuppressWarnings("java:S3776")
    private int processAutoNumGroup(List<XDDFTextParagraph> paragraphs, int index, int level,
            List<Integer> levelCount, StringBuilder out) {
        XDDFTextParagraph p = paragraphs.get(index);

        // The rules for generating the auto numbers are as follows. If the
        // following paragraph is also an auto-number, has the same type/scheme
        // (and startAt if defined on this paragraph) then they are considered
        // part of the same group. An empty bullet paragraph is counted as part
        // of the same group but does not increment the count for the group.
        // A change of type, startAt or the paragraph not being a bullet resets
        // the count for that level to 1.

        XDDFBulletStyleAutoNumbered style = (XDDFBulletStyleAutoNumbered) p.getDrawingBulletStyle();
        int startAt = style.getStartAt();
        AutonumberScheme scheme = style.getType();
        if (levelCount.get(level) == 0) {
            levelCount.set(level, startAt);
        }
        // indent appropriately for the level
        for (int j = 0; j < level; j++) {
            out.append('\t');
        }
        final String pText = p.getText();
        if (!pText.isEmpty()) {
            out.append(getBulletPrefix(scheme, levelCount.get(level)));
            out.append(pText);
        }
        while (true) {
            XDDFTextParagraph nextp = (index + 1) == paragraphs.size() ? null : paragraphs.get(index + 1);
            if (nextp == null) {
                break; // out of paragraphs
            }
            XDDFBulletStyle nextStyle = nextp.getDrawingBulletStyle();
            if (!(nextStyle instanceof XDDFBulletStyleCharacter || nextStyle instanceof XDDFBulletStyleAutoNumbered)
                    || !(p.getDrawingBulletStyle() instanceof XDDFBulletStyleAutoNumbered)) {
                break; // not an auto-number bullet
            }
            final int nextLevel = getBulletLevel(nextp);
            if (nextLevel > level) {
                // recurse into the new level group
                if (out.length() > 0) {
                    out.append('\n');
                }
                index = processAutoNumGroup(paragraphs, index + 1, nextLevel, levelCount, out);
                continue; // restart the loop given the new index
            } else if (nextLevel < level) {
                break; // changed level
            }
            AutonumberScheme nextScheme = AutonumberScheme.ARABIC_PLAIN;
            int nextStartAt = 0;
            if (nextStyle instanceof XDDFBulletStyleAutoNumbered nextAuto) {
                nextScheme = nextAuto.getType();
                nextStartAt = nextAuto.getStartAt();
            }

            if (nextScheme == scheme && nextStartAt == startAt) {
                // bullet is valid, so increment the index
                ++index;
                if (out.length() > 0) {
                    out.append('\n');
                }
                // indent for the level
                for (int j = 0; j < level; j++) {
                    out.append('\t');
                }
                // check for empty text - only output a bullet if there is text,
                // but it is still part of the group
                final String npText = nextp.getText();
                if (!npText.isEmpty()) {
                    // increment the count for this level
                    levelCount.set(level, levelCount.get(level) + 1);
                    out.append(getBulletPrefix(nextScheme, levelCount.get(level)));
                    out.append(npText);
                }
            } else {
                // something doesn't match so stop
                break;
            }
        }
        // end of the group so reset the count for this level
        levelCount.set(level, 0);

        return index;
    }

    private String getBulletPrefix(AutonumberScheme scheme, int value) {
        StringBuilder out = new StringBuilder();
        switch (scheme) {
        case ALPHABETIC_LOWERCASE_PARENTHESES_BOTH:
        case ALPHABETIC_LOWERCASE_PARENTHESIS_RIGHT:
            if (scheme == AutonumberScheme.ALPHABETIC_LOWERCASE_PARENTHESES_BOTH) {
                out.append('(');
            }
            out.append(valueToAlpha(value).toLowerCase(Locale.ROOT));
            out.append(')');
            break;
        case ALPHABETIC_UPPERCASE_PARENTHESES_BOTH:
        case ALPHABETIC_UPPERCASE_PARENTHESIS_RIGHT:
            if (scheme == AutonumberScheme.ALPHABETIC_UPPERCASE_PARENTHESES_BOTH) {
                out.append('(');
            }
            out.append(valueToAlpha(value));
            out.append(')');
            break;
        case ALPHABETIC_LOWERCASE_PERIOD:
            out.append(valueToAlpha(value).toLowerCase(Locale.ROOT));
            out.append('.');
            break;
        case ALPHABETIC_UPPERCASE_PERIOD:
            out.append(valueToAlpha(value));
            out.append('.');
            break;
        case ARABIC_PARENTHESES_BOTH:
        case ARABIC_PARENTHESIS_RIGHT:
            if (scheme == AutonumberScheme.ARABIC_PARENTHESES_BOTH) {
                out.append('(');
            }
            out.append(value);
            out.append(')');
            break;
        case ARABIC_PERIOD:
            out.append(value);
            out.append('.');
            break;
        case ARABIC_PLAIN:
            out.append(value);
            break;
        case ROMAN_LOWERCASE_PARENTHESES_BOTH:
        case ROMAN_LOWERCASE_PARENTHESIS_RIGHT:
            if (scheme == AutonumberScheme.ROMAN_LOWERCASE_PARENTHESES_BOTH) {
                out.append('(');
            }
            out.append(valueToRoman(value).toLowerCase(Locale.ROOT));
            out.append(')');
            break;
        case ROMAN_UPPERCASE_PARENTHESES_BOTH:
        case ROMAN_UPPERCASE_PARENTHESIS_RIGHT:
            if (scheme == AutonumberScheme.ROMAN_UPPERCASE_PARENTHESES_BOTH) {
                out.append('(');
            }
            out.append(valueToRoman(value));
            out.append(')');
            break;
        case ROMAN_LOWERCASE_PERIOD:
            out.append(valueToRoman(value).toLowerCase(Locale.ROOT));
            out.append('.');
            break;
        case ROMAN_UPPERCASE_PERIOD:
            out.append(valueToRoman(value));
            out.append('.');
            break;
        default:
            out.append('\u2022'); // can't set the font to wingdings so use the default bullet character
            break;
        }
        out.append(" ");
        return out.toString();
    }

    /**
     * Convert an integer to its alpha equivalent e.g. 1 = A, 2 = B, 27 = AA etc
     */
    private String valueToAlpha(int value) {
        StringBuilder alpha = new StringBuilder();
        int modulo;
        while (value > 0) {
            modulo = (value - 1) % 26;
            alpha.append((char) (65 + modulo));
            value = (value - modulo) / 26;
        }
        alpha.reverse();
        return alpha.toString();
    }

    private static final String[] ROMAN_CHARS = { "M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I" };
    private static final int[] ROMAN_ALPHA_VALUES = { 1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1 };

    /**
     * Convert an integer to its roman equivalent e.g. 1 = I, 9 = IX etc
     */
    private String valueToRoman(int value) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; value > 0 && i < ROMAN_CHARS.length; i++) {
            while (ROMAN_ALPHA_VALUES[i] <= value) {
                out.append(ROMAN_CHARS[i]);
                value -= ROMAN_ALPHA_VALUES[i];
            }
        }
        return out.toString();
    }

    /**
     * Removes all text from the body, but keeps the first paragraph and its
     * paragraph properties.
     *
     * @since 6.1.0
     */
    public void clearText() {
        syncParagraphs();
        if (_paragraphs.isEmpty()) {
            return;
        }
        for (int i = _paragraphs.size() - 1; i > 0; i--) {
            removeParagraph(i);
        }
        _paragraphs.get(0).clearButKeepProperties();
    }

    /**
     * Sets the text of this body, keeping the properties of the first paragraph.
     *
     * @param text the text, which may contain multiple paragraphs separated by
     *             {@code \r} or {@code \n} and line breaks separated by
     *             {@code \u000b}
     * @return the last text run of the potentially split text, or {@code null}
     *         if the text is {@code null}
     */
    public XDDFTextRun setText(String text) {
        syncParagraphs();
        if (!_paragraphs.isEmpty()) {
            for (int i = _paragraphs.size() - 1; i > 0; i--) {
                removeParagraph(i);
            }
            _paragraphs.get(0).clearButKeepProperties();
        }
        return appendText(text, false);
    }

    /**
     * Appends the given text to this body.
     *
     * @param text the text, which may contain multiple paragraphs separated by
     *             {@code \r} or {@code \n} and line breaks separated by
     *             {@code \u000b}
     * @param newParagraph whether the text should start in a new paragraph
     * @return the last text run of the appended text, or {@code null} if the
     *         text is {@code null}
     * @since 6.1.0
     */
    public XDDFTextRun appendText(String text, boolean newParagraph) {
        if (text == null) {
            return null;
        }

        // copy properties from last paragraph / text run or paragraph end marker
        CTTextParagraphProperties otherPPr = null;
        CTTextCharacterProperties otherRPr = null;

        boolean firstPara;
        XDDFTextParagraph para;
        List<? extends XDDFTextParagraph> paragraphs = getParagraphs();
        if (paragraphs.isEmpty()) {
            firstPara = false;
            para = null;
        } else {
            firstPara = !newParagraph;
            para = paragraphs.get(paragraphs.size() - 1);
            CTTextParagraph ctp = para.getXmlObject();
            otherPPr = ctp.getPPr();
            List<? extends XDDFTextRun> runs = para.getTextRuns();
            if (!runs.isEmpty()) {
                XDDFTextRun r0 = runs.get(runs.size() - 1);
                otherRPr = r0.getProperties();
                if (otherRPr == null) {
                    otherRPr = ctp.getEndParaRPr();
                }
            }
        }

        XDDFTextRun run = null;
        for (String lineTxt : text.split("\\r\\n?|\\n")) {
            if (!firstPara) {
                if (para != null) {
                    CTTextParagraph ctp = para.getXmlObject();
                    CTTextCharacterProperties unexpectedRPr = ctp.getEndParaRPr();
                    if (unexpectedRPr != null && unexpectedRPr != otherRPr) {
                        ctp.unsetEndParaRPr();
                    }
                }
                para = addNewParagraph();
                if (otherPPr != null) {
                    para.getXmlObject().setPPr(otherPPr);
                }
            }
            boolean firstRun = true;
            for (String runText : lineTxt.split("[\u000b]")) {
                if (!firstRun) {
                    para.appendLineBreak();
                }
                run = para.appendRegularRun(runText);
                if (otherRPr != null) {
                    run.getRPr(true).set(otherRPr);
                }
                firstRun = false;
            }
            firstPara = false;
        }

        return run;
    }

    /**
     * Creates the paragraph wrapper for the given XML paragraph.
     * Subclasses override this to return their specific paragraph implementations.
     *
     * @param paragraph the XML paragraph
     * @return the paragraph wrapper
     * @since 6.1.0
     */
    @Internal
    protected XDDFTextParagraph newTextParagraph(CTTextParagraph paragraph) {
        return new XDDFTextParagraph(paragraph, this);
    }

    public XDDFTextParagraph addNewParagraph() {
        prepareParagraphAdd();
        XDDFTextParagraph paragraph = newTextParagraph(_body.addNewP());
        _paragraphs.add(paragraph);
        return paragraph;
    }

    public XDDFTextParagraph insertNewParagraph(int index) {
        prepareParagraphAdd();
        XDDFTextParagraph paragraph = newTextParagraph(_body.insertNewP(index));
        _paragraphs.add(index, paragraph);
        return paragraph;
    }

    /**
     * Appends a copy of the given XML paragraph.
     *
     * @param paragraph the paragraph to copy
     * @return the new paragraph wrapper
     * @since 6.1.0
     */
    @Internal
    public XDDFTextParagraph addNewParagraph(CTTextParagraph paragraph) {
        prepareParagraphAdd();
        CTTextParagraph p = _body.addNewP();
        p.set(paragraph);
        XDDFTextParagraph wrapper = newTextParagraph(p);
        _paragraphs.add(wrapper);
        return wrapper;
    }

    /**
     * Synchronizes the paragraph cache before a paragraph is added and makes sure
     * the required body properties exist, so that the resulting text body is valid.
     */
    private void prepareParagraphAdd() {
        syncParagraphs();
        if (_body.getBodyPr() == null) {
            _body.addNewBodyPr();
        }
    }

    public void removeParagraph(int index) {
        syncParagraphs();
        _body.removeP(index);
        _paragraphs.remove(index);
    }

    /**
     * Removes the given paragraph by identity.
     *
     * @param paragraph the paragraph to remove
     * @return whether the paragraph was removed
     * @since 6.1.0
     */
    @Internal
    public boolean removeParagraph(XDDFTextParagraph paragraph) {
        syncParagraphs();
        final int index = indexOfIdentity(paragraph);
        if (index < 0) {
            return false;
        }
        final CTTextParagraph xml = paragraph.getXmlObject();
        final CTTextParagraph[] ps = _body.getPArray();
        for (int i = 0; i < ps.length; i++) {
            if (ps[i] == xml) {
                _body.removeP(i);
                _paragraphs.remove(index);
                return true;
            }
        }
        return false;
    }

    /**
     * Removes all paragraphs from the text body.
     *
     * @since 6.1.0
     */
    @Internal
    public void clearParagraphs() {
        for (int i = _body.sizeOfPArray() - 1; i >= 0; i--) {
            _body.removeP(i);
        }
        _paragraphs.clear();
    }

    public XDDFTextParagraph getParagraph(int index) {
        syncParagraphs();
        return _paragraphs.get(index);
    }

    public List<? extends XDDFTextParagraph> getParagraphs() {
        syncParagraphs();
        return Collections.unmodifiableList(_paragraphs);
    }

    /**
     * Synchronizes the paragraph wrapper cache with the underlying XML.
     * Wrappers of paragraphs which are still present are kept, so that object
     * identity is stable even when the XML is modified directly.
     */
    private void syncParagraphs() {
        final CTTextParagraph[] current = _body.getPArray();
        final List<XDDFTextParagraph> previous = new ArrayList<>(_paragraphs);
        final List<XDDFTextParagraph> updated = new ArrayList<>(current.length);
        for (CTTextParagraph p : current) {
            XDDFTextParagraph found = null;
            for (Iterator<XDDFTextParagraph> it = previous.iterator(); it.hasNext();) {
                XDDFTextParagraph candidate = it.next();
                if (candidate.getXmlObject() == p) {
                    found = candidate;
                    it.remove();
                    break;
                }
            }
            updated.add(found == null ? newTextParagraph(p) : found);
        }
        if (!updated.equals(_paragraphs)) {
            _paragraphs.clear();
            _paragraphs.addAll(updated);
        }
    }

    private int indexOfIdentity(XDDFTextParagraph paragraph) {
        for (int i = 0; i < _paragraphs.size(); i++) {
            if (_paragraphs.get(i) == paragraph) {
                return i;
            }
        }
        return -1;
    }

    public XDDFBodyProperties getBodyProperties() {
        return new XDDFBodyProperties(_body.getBodyPr());
    }

    public void setBodyProperties(XDDFBodyProperties properties) {
        if (properties == null) {
            _body.addNewBodyPr();
        } else {
            _body.setBodyPr(properties.getXmlObject());
        }
    }

    public XDDFParagraphProperties getDefaultProperties() {
        if (_body.isSetLstStyle() && _body.getLstStyle().isSetDefPPr()) {
            return new XDDFParagraphProperties(_body.getLstStyle().getDefPPr());
        } else {
            return null;
        }
    }

    public void setDefaultProperties(XDDFParagraphProperties properties) {
        if (properties == null) {
            if (_body.isSetLstStyle()) {
                CTTextListStyle style = _body.getLstStyle();
                if (style.isSetDefPPr()) {
                    style.unsetDefPPr();
                }
            }
        } else {
            CTTextListStyle style = _body.isSetLstStyle() ? _body.getLstStyle() : _body.addNewLstStyle();
            style.setDefPPr(properties.getXmlObject());
        }
    }

    public XDDFParagraphProperties getLevel1Properties() {
        if (_body.isSetLstStyle() && _body.getLstStyle().isSetLvl1PPr()) {
            return new XDDFParagraphProperties(_body.getLstStyle().getLvl1PPr());
        } else {
            return null;
        }
    }

    public void setLevel1Properties(XDDFParagraphProperties properties) {
        if (properties == null) {
            if (_body.isSetLstStyle()) {
                CTTextListStyle style = _body.getLstStyle();
                if (style.isSetLvl1PPr()) {
                    style.unsetLvl1PPr();
                }
            }
        } else {
            CTTextListStyle style = _body.isSetLstStyle() ? _body.getLstStyle() : _body.addNewLstStyle();
            style.setLvl1PPr(properties.getXmlObject());
        }
    }

    public XDDFParagraphProperties getLevel2Properties() {
        if (_body.isSetLstStyle() && _body.getLstStyle().isSetLvl2PPr()) {
            return new XDDFParagraphProperties(_body.getLstStyle().getLvl2PPr());
        } else {
            return null;
        }
    }

    public void setLevel2Properties(XDDFParagraphProperties properties) {
        if (properties == null) {
            if (_body.isSetLstStyle()) {
                CTTextListStyle style = _body.getLstStyle();
                if (style.isSetLvl2PPr()) {
                    style.unsetLvl2PPr();
                }
            }
        } else {
            CTTextListStyle style = _body.isSetLstStyle() ? _body.getLstStyle() : _body.addNewLstStyle();
            style.setLvl2PPr(properties.getXmlObject());
        }
    }

    public XDDFParagraphProperties getLevel3Properties() {
        if (_body.isSetLstStyle() && _body.getLstStyle().isSetLvl3PPr()) {
            return new XDDFParagraphProperties(_body.getLstStyle().getLvl3PPr());
        } else {
            return null;
        }
    }

    public void setLevel3Properties(XDDFParagraphProperties properties) {
        if (properties == null) {
            if (_body.isSetLstStyle()) {
                CTTextListStyle style = _body.getLstStyle();
                if (style.isSetLvl3PPr()) {
                    style.unsetLvl3PPr();
                }
            }
        } else {
            CTTextListStyle style = _body.isSetLstStyle() ? _body.getLstStyle() : _body.addNewLstStyle();
            style.setLvl3PPr(properties.getXmlObject());
        }
    }

    public XDDFParagraphProperties getLevel4Properties() {
        if (_body.isSetLstStyle() && _body.getLstStyle().isSetLvl4PPr()) {
            return new XDDFParagraphProperties(_body.getLstStyle().getLvl4PPr());
        } else {
            return null;
        }
    }

    public void setLevel4Properties(XDDFParagraphProperties properties) {
        if (properties == null) {
            if (_body.isSetLstStyle()) {
                CTTextListStyle style = _body.getLstStyle();
                if (style.isSetLvl4PPr()) {
                    style.unsetLvl4PPr();
                }
            }
        } else {
            CTTextListStyle style = _body.isSetLstStyle() ? _body.getLstStyle() : _body.addNewLstStyle();
            style.setLvl4PPr(properties.getXmlObject());
        }
    }

    public XDDFParagraphProperties getLevel5Properties() {
        if (_body.isSetLstStyle() && _body.getLstStyle().isSetLvl5PPr()) {
            return new XDDFParagraphProperties(_body.getLstStyle().getLvl5PPr());
        } else {
            return null;
        }
    }

    public void setLevel5Properties(XDDFParagraphProperties properties) {
        if (properties == null) {
            if (_body.isSetLstStyle()) {
                CTTextListStyle style = _body.getLstStyle();
                if (style.isSetLvl5PPr()) {
                    style.unsetLvl5PPr();
                }
            }
        } else {
            CTTextListStyle style = _body.isSetLstStyle() ? _body.getLstStyle() : _body.addNewLstStyle();
            style.setLvl5PPr(properties.getXmlObject());
        }
    }

    public XDDFParagraphProperties getLevel6Properties() {
        if (_body.isSetLstStyle() && _body.getLstStyle().isSetLvl6PPr()) {
            return new XDDFParagraphProperties(_body.getLstStyle().getLvl6PPr());
        } else {
            return null;
        }
    }

    public void setLevel6Properties(XDDFParagraphProperties properties) {
        if (properties == null) {
            if (_body.isSetLstStyle()) {
                CTTextListStyle style = _body.getLstStyle();
                if (style.isSetLvl6PPr()) {
                    style.unsetLvl6PPr();
                }
            }
        } else {
            CTTextListStyle style = _body.isSetLstStyle() ? _body.getLstStyle() : _body.addNewLstStyle();
            style.setLvl6PPr(properties.getXmlObject());
        }
    }

    public XDDFParagraphProperties getLevel7Properties() {
        if (_body.isSetLstStyle() && _body.getLstStyle().isSetLvl7PPr()) {
            return new XDDFParagraphProperties(_body.getLstStyle().getLvl7PPr());
        } else {
            return null;
        }
    }

    public void setLevel7Properties(XDDFParagraphProperties properties) {
        if (properties == null) {
            if (_body.isSetLstStyle()) {
                CTTextListStyle style = _body.getLstStyle();
                if (style.isSetLvl7PPr()) {
                    style.unsetLvl7PPr();
                }
            }
        } else {
            CTTextListStyle style = _body.isSetLstStyle() ? _body.getLstStyle() : _body.addNewLstStyle();
            style.setLvl7PPr(properties.getXmlObject());
        }
    }

    public XDDFParagraphProperties getLevel8Properties() {
        if (_body.isSetLstStyle() && _body.getLstStyle().isSetLvl8PPr()) {
            return new XDDFParagraphProperties(_body.getLstStyle().getLvl8PPr());
        } else {
            return null;
        }
    }

    public void setLevel8Properties(XDDFParagraphProperties properties) {
        if (properties == null) {
            if (_body.isSetLstStyle()) {
                CTTextListStyle style = _body.getLstStyle();
                if (style.isSetLvl8PPr()) {
                    style.unsetLvl8PPr();
                }
            }
        } else {
            CTTextListStyle style = _body.isSetLstStyle() ? _body.getLstStyle() : _body.addNewLstStyle();
            style.setLvl8PPr(properties.getXmlObject());
        }
    }

    public XDDFParagraphProperties getLevel9Properties() {
        if (_body.isSetLstStyle() && _body.getLstStyle().isSetLvl9PPr()) {
            return new XDDFParagraphProperties(_body.getLstStyle().getLvl9PPr());
        } else {
            return null;
        }
    }

    public void setLevel9Properties(XDDFParagraphProperties properties) {
        if (properties == null) {
            if (_body.isSetLstStyle()) {
                CTTextListStyle style = _body.getLstStyle();
                if (style.isSetLvl9PPr()) {
                    style.unsetLvl9PPr();
                }
            }
        } else {
            CTTextListStyle style = _body.isSetLstStyle() ? _body.getLstStyle() : _body.addNewLstStyle();
            style.setLvl9PPr(properties.getXmlObject());
        }
    }

    @Internal
    protected <R> Optional<R> findDefinedParagraphProperty(Predicate<CTTextParagraphProperties> isSet,
        Function<CTTextParagraphProperties, R> getter, int level) {
        if (_body.isSetLstStyle() && level >= 0) {
            CTTextListStyle list = _body.getLstStyle();
            CTTextParagraphProperties props = level == 0 ? list.getDefPPr() : retrieveProperties(list, level);
            if (props != null && isSet.test(props)) {
                return Optional.of(getter.apply(props));
            } else {
                return findDefinedParagraphProperty(isSet, getter, level - 1);
            }
        } else if (_parent != null) {
            return _parent.findDefinedParagraphProperty(isSet, getter);
        } else {
            return Optional.empty();
        }
    }

    @Internal
    protected <R> Optional<R> findDefinedRunProperty(Predicate<CTTextCharacterProperties> isSet,
        Function<CTTextCharacterProperties, R> getter, int level) {
        if (_body.isSetLstStyle() && level >= 0) {
            CTTextListStyle list = _body.getLstStyle();
            CTTextParagraphProperties props = level == 0 ? list.getDefPPr() : retrieveProperties(list, level);
            if (props != null && props.isSetDefRPr() && isSet.test(props.getDefRPr())) {
                return Optional.of(getter.apply(props.getDefRPr()));
            } else {
                return findDefinedRunProperty(isSet, getter, level - 1);
            }
        } else if (_parent != null) {
            return _parent.findDefinedRunProperty(isSet, getter);
        } else {
            return Optional.empty();
        }
    }

    private CTTextParagraphProperties retrieveProperties(CTTextListStyle list, int level) {
        switch (level) {
        case 1:
            if (list.isSetLvl1PPr()) {
                return list.getLvl1PPr();
            } else {
                return null;
            }
        case 2:
            if (list.isSetLvl2PPr()) {
                return list.getLvl2PPr();
            } else {
                return null;
            }
        case 3:
            if (list.isSetLvl3PPr()) {
                return list.getLvl3PPr();
            } else {
                return null;
            }
        case 4:
            if (list.isSetLvl4PPr()) {
                return list.getLvl4PPr();
            } else {
                return null;
            }
        case 5:
            if (list.isSetLvl5PPr()) {
                return list.getLvl5PPr();
            } else {
                return null;
            }
        case 6:
            if (list.isSetLvl6PPr()) {
                return list.getLvl6PPr();
            } else {
                return null;
            }
        case 7:
            if (list.isSetLvl7PPr()) {
                return list.getLvl7PPr();
            } else {
                return null;
            }
        case 8:
            if (list.isSetLvl8PPr()) {
                return list.getLvl8PPr();
            } else {
                return null;
            }
        case 9:
            if (list.isSetLvl9PPr()) {
                return list.getLvl9PPr();
            } else {
                return null;
            }
        default:
            return null;
        }
    }
}
