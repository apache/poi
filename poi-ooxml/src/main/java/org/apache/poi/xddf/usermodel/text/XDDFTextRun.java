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

import java.awt.Color;
import java.util.LinkedList;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

import org.apache.poi.common.usermodel.fonts.FontGroup;
import org.apache.poi.ooxml.POIXMLRelation;
import org.apache.poi.ooxml.util.POIXMLUnits;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackagePartName;
import org.apache.poi.openxml4j.opc.PackageRelationship;
import org.apache.poi.openxml4j.opc.TargetMode;
import org.apache.poi.util.Beta;
import org.apache.poi.util.Internal;
import org.apache.poi.util.MathUtil;
import org.apache.poi.util.Removal;
import org.apache.poi.util.Units;
import org.apache.poi.xddf.usermodel.XDDFColor;
import org.apache.poi.xddf.usermodel.XDDFFillProperties;
import org.apache.poi.xddf.usermodel.XDDFLineProperties;
import org.apache.poi.xddf.usermodel.XDDFPositiveFixedPercentage;
import org.apache.poi.xddf.usermodel.XDDFSolidFillProperties;
import org.apache.xmlbeans.XmlObject;
import org.openxmlformats.schemas.drawingml.x2006.main.CTRegularTextRun;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextCharacterProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextField;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextFont;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextLineBreak;
import org.openxmlformats.schemas.drawingml.x2006.main.STTextCapsType;
import org.openxmlformats.schemas.drawingml.x2006.main.STTextStrikeType;
import org.openxmlformats.schemas.drawingml.x2006.main.STTextUnderlineType;

@Beta
public class XDDFTextRun {
    protected final XDDFTextParagraph _parent;
    private XDDFRunProperties _properties;
    private final CTTextLineBreak _tlb;
    private final CTTextField _tf;
    private final CTRegularTextRun _rtr;

    @Internal
    protected XDDFTextRun(CTTextLineBreak run, XDDFTextParagraph parent) {
        this._tlb = run;
        this._tf = null;
        this._rtr = null;
        this._parent = parent;
    }

    @Internal
    protected XDDFTextRun(CTTextField run, XDDFTextParagraph parent) {
        this._tlb = null;
        this._tf = run;
        this._rtr = null;
        this._parent = parent;
    }

    @Internal
    protected XDDFTextRun(CTRegularTextRun run, XDDFTextParagraph parent) {
        this._tlb = null;
        this._tf = null;
        this._rtr = run;
        this._parent = parent;
    }

    /**
     * Return the text run xmlbeans object.
     * Depending on the type of text run, this can be {@link CTTextField},
     * {@link CTTextLineBreak} or usually a {@link CTRegularTextRun}
     *
     * @return the xmlbeans object
     * @since 6.1.0
     */
    @Internal
    public XmlObject getXmlObject(){
        if (isLineBreak()) {
            return _tlb;
        } else if (isField()) {
            return _tf;
        } else {
            return _rtr;
        }
    }

    /**
     * @return the raw text of this run
     * @deprecated use {@link #getText()} instead
     * @since 6.1.0
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public String getRawText() {
        return getText();
    }

    /**
     * @return the containing paragraph
     * @deprecated use {@link #getParentParagraph()} instead
     * @since 6.1.0
     */
    @Deprecated
    public XDDFTextParagraph getParagraph() {
        return getParentParagraph();
    }

    /**
     * Returns the font family for the font group which matches the first character of the run.
     *
     * @return the font family or {@code null} if not set
     * @since 6.1.0
     */
    public String getFontFamily() {
        return getFontFamily(null);
    }

    /**
     * Returns the font family for the given font group.
     *
     * @param fontGroup the font group, if {@code null} the group matching the first character is used
     * @return the font family or {@code null} if not set
     * @since 6.1.0
     */
    public String getFontFamily(FontGroup fontGroup) {
        return findFont(resolveFontGroup(fontGroup))
            .map(CTTextFont::getTypeface)
            .orElse(null);
    }

    /**
     * Returns the combined pitch and family byte for the font group which matches the first
     * character of the run, or {@code 0} if not set.
     *
     * @return the combined pitch and family
     * @since 6.1.0
     */
    public byte getPitchAndFamily() {
        return findFont(resolveFontGroup(null))
            .map(CTTextFont::getPitchFamily)
            .orElse((byte) 0);
    }

    private FontGroup resolveFontGroup(FontGroup fontGroup) {
        return (fontGroup != null) ? fontGroup : FontGroup.getFontGroupFirst(getText());
    }

    private Optional<CTTextFont> findFont(FontGroup fontGroup) {
        return switch (fontGroup) {
            case COMPLEX_SCRIPT -> findDefinedProperty(
                CTTextCharacterProperties::isSetCs, CTTextCharacterProperties::getCs);
            case EAST_ASIAN -> findDefinedProperty(
                CTTextCharacterProperties::isSetEa, CTTextCharacterProperties::getEa);
            case LATIN -> findDefinedProperty(
                CTTextCharacterProperties::isSetLatin, CTTextCharacterProperties::getLatin);
            case SYMBOL -> findDefinedProperty(
                CTTextCharacterProperties::isSetSym, CTTextCharacterProperties::getSym);
        };
    }

    /**
     * @return whether the text is underlined
     * @deprecated use {@link #isUnderlined()} instead
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public boolean isUnderline() {
        return isUnderlined();
    }

    public XDDFTextParagraph getParentParagraph() {
        return _parent;
    }

    public boolean isLineBreak() {
        return _tlb != null;
    }

    public boolean isField() {
        return _tf != null;
    }

    public boolean isRegularRun() {
        return _rtr != null;
    }

    public String getText() {
        if (isLineBreak()) {
            return "\n";
        } else if (isField()) {
            return _tf.getT();
        } else {
            return _rtr.getT();
        }
    }

    public void setText(String text) {
        if (isField()) {
            _tf.setT(text);
        } else if (isRegularRun()) {
            _rtr.setT(text);
        } else {
            throw new IllegalStateException("You cannot change text of a line break, it is always '\\n'");
        }
    }

    public void setDirty(Boolean dirty) {
        getOrCreateProperties().setDirty(dirty);
    }

    public Boolean getDirty() {
        return findDefinedProperty(
                CTTextCharacterProperties::isSetDirty,
                CTTextCharacterProperties::getDirty)
            .orElse(null);
    }

    public void setSpellError(Boolean error) {
        getOrCreateProperties().setSpellError(error);
    }

    public Boolean getSpellError() {
        return findDefinedProperty(
                CTTextCharacterProperties::isSetErr,
                CTTextCharacterProperties::getErr)
            .orElse(null);
    }

    public void setNoProof(Boolean noproof) {
        getOrCreateProperties().setNoProof(noproof);
    }

    public Boolean getNoProof() {
        return findDefinedProperty(
                CTTextCharacterProperties::isSetNoProof,
                CTTextCharacterProperties::getNoProof)
            .orElse(null);
    }

    public void setNormalizeHeights(Boolean normalize) {
        getOrCreateProperties().setNormalizeHeights(normalize);
    }

    public Boolean getNormalizeHeights() {
        return findDefinedProperty(
                CTTextCharacterProperties::isSetNormalizeH,
                CTTextCharacterProperties::getNormalizeH)
            .orElse(null);
    }

    public void setKumimoji(Boolean kumimoji) {
        getOrCreateProperties().setKumimoji(kumimoji);
    }

    public boolean isKumimoji() {
        return findDefinedProperty(
                CTTextCharacterProperties::isSetKumimoji,
                CTTextCharacterProperties::getKumimoji)
            .orElse(false);
    }

    /**
     * Specifies whether this run of text will be formatted as bold text.
     *
     * @param bold
     *            whether this run of text will be formatted as bold text.
     */
    public void setBold(Boolean bold) {
        getOrCreateProperties().setBold(bold);
    }

    /**
     * @return whether this run of text is formatted as bold text.
     */
    public boolean isBold() {
        return findDefinedProperty(
                CTTextCharacterProperties::isSetB,
                CTTextCharacterProperties::getB)
            .orElse(false);
    }

    /**
     * @param italic
     *            whether this run of text is formatted as italic text.
     */
    public void setItalic(Boolean italic) {
        getOrCreateProperties().setItalic(italic);
    }

    /**
     * @return whether this run of text is formatted as italic text.
     */
    public boolean isItalic() {
        return findDefinedProperty(
                CTTextCharacterProperties::isSetI,
                CTTextCharacterProperties::getI)
            .orElse(false);
    }

    /**
     * @param strike
     *            which strike style this run of text is formatted with.
     * @since 6.1.0
     */
    public void setStrikethrough(StrikeType strike) {
        getOrCreateProperties().setStrikethrough(strike);
    }

    /**
     * @return whether this run of text is formatted as striked text.
     * @since 6.1.0
     */
    public boolean isStrikethrough() {
        return findDefinedProperty(
                CTTextCharacterProperties::isSetStrike,
                CTTextCharacterProperties::getStrike)
            .map(strike -> strike != STTextStrikeType.NO_STRIKE)
            .orElse(false);
    }

    /**
     * @return which strike style this run of text is formatted with.
     * @since 6.1.0
     */
    public StrikeType getStrikethrough() {
        return findDefinedProperty(
                CTTextCharacterProperties::isSetStrike,
                CTTextCharacterProperties::getStrike)
            .map(StrikeType::valueOf)
            .orElse(StrikeType.NO_STRIKE);
    }

    /**
     * @param underline
     *            which underline style this run of text is formatted with.
     */
    public void setUnderline(UnderlineType underline) {
        getOrCreateProperties().setUnderline(underline);
    }

    /**
     * @return whether this run of text is formatted as underlined text.
     * @since 6.1.0
     */
    public boolean isUnderlined() {
        return findDefinedProperty(
                CTTextCharacterProperties::isSetU,
                CTTextCharacterProperties::getU)
            .map(underline -> underline != STTextUnderlineType.NONE)
            .orElse(false);
    }

    /**
     * @return which underline style this run of text is formatted with.
     */
    public UnderlineType getUnderline() {
        return findDefinedProperty(
                CTTextCharacterProperties::isSetU,
                CTTextCharacterProperties::getU)
            .map(UnderlineType::valueOf)
            .orElse(UnderlineType.NONE);
    }

    /**
     * @param caps
     *            which caps style this run of text is formatted with.
     * @since 6.1.0
     */
    public void setCapitals(CapitalsType caps) {
        getOrCreateProperties().setCapitals(caps);
    }

    /**
     * @return whether this run of text is formatted as capitalized text.
     */
    public boolean isCapitals() {
        return findDefinedProperty(
                CTTextCharacterProperties::isSetCap,
                CTTextCharacterProperties::getCap)
            .map(caps -> caps != STTextCapsType.NONE)
            .orElse(false);
    }

    /**
     * @return which caps style this run of text is formatted with.
     */
    public CapitalsType getCapitals() {
        return findDefinedProperty(
                CTTextCharacterProperties::isSetCap,
                CTTextCharacterProperties::getCap)
            .map(CapitalsType::valueOf)
            .orElse(CapitalsType.NONE);
    }

    /**
     * @return whether a run of text will be formatted as a subscript text.
     *         Default is false.
     */
    public boolean isSubscript() {
        return findDefinedProperty(
                CTTextCharacterProperties::isSetBaseline,
                CTTextCharacterProperties::xgetBaseline)
            .map(POIXMLUnits::parsePercent)
            .map(baseline -> baseline < 0)
            .orElse(false);
    }

    /**
     * @return whether a run of text will be formatted as a superscript text.
     *         Default is false.
     */
    public boolean isSuperscript() {
        return findDefinedProperty(
                CTTextCharacterProperties::isSetBaseline,
                CTTextCharacterProperties::xgetBaseline)
            .map(POIXMLUnits::parsePercent)
            .map(baseline -> baseline > 0)
            .orElse(false);
    }

    /**
     *  Set the baseline for both the superscript and subscript fonts.
     *  <p>
     *     The size is specified using a percentage.
     *     Positive values indicate superscript, negative values indicate subscript.
     *  </p>
     *  <p>
     *      The values {@code null} or {@code 0.0} unset the baseline offset for this run.
     *  </p>
     *
     * @param offset
     */
    public void setBaseline(Double offset) {
        if (offset == null || offset == 0.0) {
            getOrCreateProperties().setBaseline(null);
        } else {
            getOrCreateProperties().setBaseline(MathUtil.safeDoubleToInt(offset * 1000));
        }
    }

    /**
     * Set whether the text in this run is formatted as superscript.
     * <p>
     * The size is specified using a percentage.
     * </p>
     *
     * @param offset
     */
    public void setSuperscript(Double offset) {
        setBaseline(offset == null ? null : Math.abs(offset));
    }

    /**
     * Set whether the text in this run is formatted as subscript.
     * <p>
     * The size is specified using a percentage.
     * </p>
     *
     * @param offset
     */
    public void setSubscript(Double offset) {
        setBaseline(offset == null ? null : -Math.abs(offset));
    }

    public void setFillProperties(XDDFFillProperties properties) {
        getOrCreateProperties().setFillProperties(properties);
    }

    /**
     * @since 6.1.0
     */
    public void setSolidFontColor(XDDFColor color) {
        XDDFSolidFillProperties props = new XDDFSolidFillProperties();
        props.setColor(color);
        setFillProperties(props);
    }

    /**
     * @since 6.1.0
     */
    public XDDFColor getSolidFontColor() {
        XDDFSolidFillProperties solid = findDefinedProperty(
                CTTextCharacterProperties::isSetSolidFill,
                CTTextCharacterProperties::getSolidFill)
            .map(XDDFSolidFillProperties::new)
            .orElse(new XDDFSolidFillProperties());
        return solid.getColor();
    }

    /**
     * Returns the fonts which are effective for this run, in the order complex script,
     * east asian, latin and symbol. The returned fonts may be inherited from the paragraph
     * or text body defaults, therefore the setters of {@link XDDFFont} should only be used
     * on fonts obtained from {@link #getOrCreateFont(FontGroup)}.
     *
     * @return the effective fonts
     */
    public XDDFFont[] getFonts() {
        LinkedList<XDDFFont> list = new LinkedList<>();

        findDefinedProperty(CTTextCharacterProperties::isSetCs, CTTextCharacterProperties::getCs)
            .map(font -> new XDDFFont(FontGroup.COMPLEX_SCRIPT, font))
            .ifPresent(list::add);
        findDefinedProperty(CTTextCharacterProperties::isSetEa, CTTextCharacterProperties::getEa)
            .map(font -> new XDDFFont(FontGroup.EAST_ASIAN, font))
            .ifPresent(list::add);
        findDefinedProperty(CTTextCharacterProperties::isSetLatin, CTTextCharacterProperties::getLatin)
            .map(font -> new XDDFFont(FontGroup.LATIN, font))
            .ifPresent(list::add);
        findDefinedProperty(CTTextCharacterProperties::isSetSym, CTTextCharacterProperties::getSym)
            .map(font -> new XDDFFont(FontGroup.SYMBOL, font))
            .ifPresent(list::add);

        return list.toArray(new XDDFFont[0]);
    }

    /**
     * @param size
     *            font size in points. The values {@code null} or {@code -1} unset the
     *            size for this run.
     *            <dl>
     *            <dt>Minimum inclusive =</dt>
     *            <dd>1</dd>
     *            <dt>Maximum inclusive =</dt>
     *            <dd>400</dd>
     *            </dl>
     */
    public void setFontSize(Double size) {
        getOrCreateProperties().setFontSize((size != null && size == -1.0) ? null : size);
    }


    /**
     * @return font size in points or {@code XDDFFont.DEFAULT_FONT_SIZE} if font size is not set.
     */
    public Double getFontSize() {
        Integer size = findDefinedProperty(
                CTTextCharacterProperties::isSetSz,
                CTTextCharacterProperties::getSz)
            .orElse(100 * XDDFFont.DEFAULT_FONT_SIZE); // default font size
        double scale = 1.0 / 100;
        if (_parent.getParentBody().getBodyProperties() != null) {
            scale = _parent.getParentBody().getBodyProperties().getAutoFit().getFontScale() / 10_000_000.0;
        }
        return size * scale;
    }

    /**
     * Set the kerning of characters within a text run.
     * <p>
     * The value {@code null} unsets the kerning for this run.
     * </p>
     *
     * @param kerning
     *            character kerning in points.
     *            <dl>
     *            <dt>Minimum inclusive =</dt>
     *            <dd>0</dd>
     *            <dt>Maximum inclusive =</dt>
     *            <dd>4000</dd>
     *            </dl>
     */
    public void setCharacterKerning(Double kerning) {
        getOrCreateProperties().setCharacterKerning(kerning);
    }

    /**
     *
     * @return the kerning of characters within a text run,
     * If this attribute is omitted then returns {@code null}.
     */
    public Double getCharacterKerning() {
        return findDefinedProperty(
                CTTextCharacterProperties::isSetKern,
                CTTextCharacterProperties::getKern)
            .map(kerning -> 0.01 * kerning)
            .orElse(null);
    }

    /**
     * Set the spacing between characters within a text run.
     * <p>
     * The spacing is specified in points. Positive values will cause the text to expand,
     * negative values to condense.
     * </p>
     * <p>
     * The values {@code null} or {@code 0.0} unset the spacing for this run.
     * </p>
     *
     * @param spacing
     *            character spacing in points.
     *            <dl>
     *            <dt>Minimum inclusive =</dt>
     *            <dd>-4000</dd>
     *            <dt>Maximum inclusive =</dt>
     *            <dd>4000</dd>
     *            </dl>
     */
    public void setCharacterSpacing(Double spacing) {
        getOrCreateProperties().setCharacterSpacing(spacing);
    }

    /**
     *
     * @return the spacing between characters within a text run,
     * {@code null} if this attribute is omitted, i.e. no adjustment is assumed.
     */
    public Double getCharacterSpacing() {
        return findDefinedProperty(
                CTTextCharacterProperties::isSetSpc,
                CTTextCharacterProperties::xgetSpc)
            .map(POIXMLUnits::parseLength)
            .map(Units::toPoints)
            .orElse(null);
    }

    public void setBookmark(String bookmark) {
        getOrCreateProperties().setBookmark(bookmark);
    }

    public String getBookmark() {
        return findDefinedProperty(
                CTTextCharacterProperties::isSetBmk,
                CTTextCharacterProperties::getBmk)
            .orElse(null);
    }

    public XDDFHyperlink linkToExternal(String url, PackagePart localPart, POIXMLRelation relation) {
        PackageRelationship rel = localPart.addExternalRelationship(url, relation.getRelation());
        XDDFHyperlink link = new XDDFHyperlink(rel.getId());
        getOrCreateProperties().setHyperlink(link);
        return link;
    }

    public XDDFHyperlink linkToAction(String action) {
        XDDFHyperlink link = new XDDFHyperlink("", action);
        getOrCreateProperties().setHyperlink(link);
        return link;
    }

    public XDDFHyperlink linkToInternal(String action, PackagePart localPart, POIXMLRelation relation, PackagePartName target) {
        PackageRelationship rel = localPart.addRelationship(target, TargetMode.INTERNAL, relation.getRelation());
        XDDFHyperlink link = new XDDFHyperlink(rel.getId(), action);
        getOrCreateProperties().setHyperlink(link);
        return link;
    }

    /**
     * @since 6.1.0
     */
    public XDDFHyperlink getLink() {
        return findDefinedProperty(
                CTTextCharacterProperties::isSetHlinkClick,
                CTTextCharacterProperties::getHlinkClick)
            .map(XDDFHyperlink::new)
            .orElse(null);
    }

    public XDDFHyperlink createMouseOver(String action) {
        XDDFHyperlink link = new XDDFHyperlink("", action);
        getOrCreateProperties().setMouseOver(link);
        return link;
    }

    public XDDFHyperlink getMouseOver() {
        return findDefinedProperty(
                CTTextCharacterProperties::isSetHlinkMouseOver,
                CTTextCharacterProperties::getHlinkMouseOver)
            .map(XDDFHyperlink::new)
            .orElse(null);
    }

    public void setLanguage(Locale lang) {
        getOrCreateProperties().setLanguage(lang);
    }

    public Locale getLanguage() {
        return findDefinedProperty(
                CTTextCharacterProperties::isSetLang,
                CTTextCharacterProperties::getLang)
            .map(Locale::forLanguageTag)
            .orElse(null);
    }

    public void setAlternativeLanguage(Locale lang) {
        getOrCreateProperties().setAlternativeLanguage(lang);
    }

    public Locale getAlternativeLanguage() {
        return findDefinedProperty(
                CTTextCharacterProperties::isSetAltLang,
                CTTextCharacterProperties::getAltLang)
            .map(Locale::forLanguageTag)
            .orElse(null);
    }

    public void setHighlight(XDDFColor color) {
        getOrCreateProperties().setHighlight(color);
    }

    public XDDFColor getHighlight() {
        return findDefinedProperty(
                CTTextCharacterProperties::isSetHighlight,
                CTTextCharacterProperties::getHighlight)
            .map(XDDFColor::forColorContainer)
            .orElse(null);
    }

    public void setLineProperties(XDDFLineProperties properties) {
        getOrCreateProperties().setLineProperties(properties);
    }

    public XDDFLineProperties getLineProperties() {
        return findDefinedProperty(
                CTTextCharacterProperties::isSetLn,
                CTTextCharacterProperties::getLn)
            .map(XDDFLineProperties::new)
            .orElse(null);
    }

    /**
     * Sets the latin font of this run.
     *
     * @param typeface the font to apply to this run, {@code null} unsets the font of all font groups
     * @since 6.1.0
     */
    public void setFont(String typeface) {
        if (typeface == null) {
            for (FontGroup group : FontGroup.values()) {
                unsetFont(group);
            }
        } else {
            setFontFamily(typeface, FontGroup.LATIN);
        }
    }

    /**
     * Sets the font family for the font group which matches the first character of the run.
     * The charset, pitch and panose info of an already existing font are preserved.
     *
     * @param typeface the font to apply to this run, {@code null} unsets the font for the group
     * @since 6.1.0
     */
    public void setFontFamily(String typeface) {
        setFontFamily(typeface, null);
    }

    /**
     * Sets the font family for the given font group.
     * The charset, pitch and panose info of an already existing font are preserved.
     *
     * @param typeface the font to apply to this run, {@code null} unsets the font for the group
     * @param fontGroup the font group, if {@code null} the group matching the first character is used
     * @since 6.1.0
     */
    public void setFontFamily(String typeface, FontGroup fontGroup) {
        FontGroup group = resolveFontGroup(fontGroup);
        if (typeface == null) {
            unsetFont(group);
        } else {
            getOrCreateFont(group).setTypeface(typeface);
        }
    }

    /**
     * Unsets the font for the given font group. Only the properties of this run are modified,
     * inherited defaults are kept.
     *
     * @param fontGroup the font group, if {@code null} the group matching the first character is used
     * @since 6.1.0
     */
    public void unsetFont(FontGroup fontGroup) {
        FontGroup group = resolveFontGroup(fontGroup);
        CTTextCharacterProperties props = getOwnProperties();
        if (props != null) {
            new XDDFRunProperties(props).unsetFont(group);
        }
    }

    /**
     * Returns the font for the given font group from the properties of this run,
     * creating it if necessary. In contrast to {@link #getFonts()}, the returned font
     * can be modified without changing inherited defaults.
     *
     * @param fontGroup the font group, if {@code null} the group matching the first character is used
     * @return the font
     * @since 6.1.0
     */
    public XDDFFont getOrCreateFont(FontGroup fontGroup) {
        FontGroup group = resolveFontGroup(fontGroup);
        return new XDDFFont(group, getOrCreateProperties().getOrCreateFont(group));
    }

    /**
     * Return the character properties of this run
     *
     * @param create if true, create an empty character properties object if it doesn't exist
     * @return the run's own character properties or null if create was false and the
     *     properties haven't been set
     * @since 6.1.0
     */
    @Internal
    public CTTextCharacterProperties getRPr(boolean create) {
        return create ? getOrCreateProps() : getOwnProperties();
    }

    private <R> Optional<R> findDefinedProperty(Predicate<CTTextCharacterProperties> isSet, Function<CTTextCharacterProperties, R> getter) {
        CTTextCharacterProperties props = getProperties();
        if (props != null && isSet.test(props)) {
            return Optional.ofNullable(getter.apply(props));
        } else if (_parent != null) {
            return _parent.findDefinedRunProperty(isSet, getter);
        } else {
            return Optional.empty();
        }
    }

    @Internal
    protected CTTextCharacterProperties getProperties() {
        CTTextCharacterProperties props = getOwnProperties();
        if (props != null) {
            return props;
        }
        XDDFRunProperties defaultProperties = _parent.getDefaultRunProperties();
        return (defaultProperties == null) ? null : defaultProperties.getXmlObject();
    }

    /**
     * Returns the character properties of this run without inheriting from the
     * paragraph or text body defaults.
     *
     * @return the run's own character properties or {@code null} if not set
     * @since 6.1.0
     */
    @Internal
    protected CTTextCharacterProperties getOwnProperties() {
        if (isLineBreak()) {
            return _tlb.isSetRPr() ? _tlb.getRPr() : null;
        } else if (isField()) {
            return _tf.isSetRPr() ? _tf.getRPr() : null;
        } else if (isRegularRun()) {
            return _rtr.isSetRPr() ? _rtr.getRPr() : null;
        } else {
            return null;
        }
    }

    /**
     * @since 6.1.0
     */
    @Internal
    protected CTTextCharacterProperties getOrCreateProps() {
        if (isLineBreak()) {
            return _tlb.isSetRPr() ? _tlb.getRPr() : _tlb.addNewRPr();
        } else if (isField()) {
            return _tf.isSetRPr() ? _tf.getRPr() : _tf.addNewRPr();
        } else if (isRegularRun()) {
            return _rtr.isSetRPr() ? _rtr.getRPr() : _rtr.addNewRPr();
        } else {
            return null;
        }
    }


    /**
     * @return the solid font color as an XDDFColor, or null if not set or not a solid fill
     * @since 6.1.0
     */
    public XDDFColor getFontColoring() {
        CTTextCharacterProperties rPr = getProperties();
        if (rPr == null || !rPr.isSetSolidFill()) {
            return null;
        }
        XDDFSolidFillProperties solid = new XDDFSolidFillProperties(rPr.getSolidFill());
        return solid.getColor();
    }

    /**
     * Sets the font color from an XDDFColor (solid fill).
     *
     * @param color the color
     * @since 6.1.0
     */
    public void setFontColoring(XDDFColor color) {
        if (color == null) {
            return;
        }
        XDDFSolidFillProperties props = new XDDFSolidFillProperties();
        props.setColor(color);
        setFillProperties(props);
    }

    /**
     * Sets the font color from an AWT Color (solid fill).
     * The opacity of the color is preserved as an alpha transform.
     *
     * @param color the color
     * @since 6.1.0
     */
    public void setFontColoring(Color color) {
        if (color == null) {
            return;
        }
        XDDFSolidFillProperties props = new XDDFSolidFillProperties(
            XDDFColor.from(new byte[]{(byte) color.getRed(), (byte) color.getGreen(), (byte) color.getBlue()}));
        if (color.getAlpha() < 255) {
            // keep the opacity, DrawingML stores the alpha as a fraction between 0 and 1
            XDDFPositiveFixedPercentage.of(props.getXmlObject().getSrgbClr().addNewAlpha())
                .setValue(color.getAlpha() / 255.0d);
        }
        setFillProperties(props);
    }

    /**
     * @deprecated use {@link setFontColoring(XDDFColor)} instead
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public void setFontColor(XDDFColor color) {
        setFontColoring(color);
    }

    /**
     * @deprecated use {@link setFontColoring(Color)} instead
     * @since 6.1.0
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public void setFontColor(Color color) {
        setFontColoring(color);
    }
    
    private XDDFRunProperties getOrCreateProperties() {
        if (_properties == null) {
            _properties = new XDDFRunProperties(getOrCreateProps());
        }
        return _properties;
    }
}
