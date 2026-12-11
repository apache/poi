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
package org.apache.poi.xssf.usermodel;

import java.awt.Color;

import org.apache.poi.common.usermodel.fonts.FontGroup;
import org.apache.poi.util.Removal;
import org.apache.poi.xddf.usermodel.XDDFColor;
import org.apache.poi.xddf.usermodel.XDDFColorRgbBinary;
import org.apache.poi.xddf.usermodel.text.StrikeType;
import org.apache.poi.xddf.usermodel.text.UnderlineType;
import org.apache.poi.xddf.usermodel.text.XDDFFont;
import org.apache.poi.xddf.usermodel.text.XDDFTextRun;
import org.openxmlformats.schemas.drawingml.x2006.main.CTRegularTextRun;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextCharacterProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextField;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextLineBreak;

/**
 * Represents a run of text within the containing text body. The run element is the
 * lowest level text separation mechanism within a text body.
 */
public class XSSFTextRun extends XDDFTextRun {

    XSSFTextRun(CTTextLineBreak r, XSSFTextParagraph p){
        super(r, p);
    }

    XSSFTextRun(CTTextField r, XSSFTextParagraph p){
        super(r, p);
    }

    XSSFTextRun(CTRegularTextRun r, XSSFTextParagraph p){
        super(r, p);
    }

    public Color getFontColor() {
        XDDFColor color = getFontColoring();
        if (color instanceof XDDFColorRgbBinary rgb) {
            return rgb.toAWTColor();
        }
        return new Color(0, 0, 0);
    }

    /**
     * @param rgb The RGB color value to set for the font
     *
     * @deprecated use {@link #setFontColoring(XDDFColor)} instead
     * @since 5.5.0
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public void setFontColor(byte[] rgb) {
        setFontColoring(XDDFColor.from(rgb));
    }

    /**
     * @return the font color as a byte array.
     *
     * @deprecated use {@link #getFontColoring()} instead
     * @since 5.5.0
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public byte[] getFontColorAsBytes() {
        XDDFColor color = getFontColoring();
        return (color instanceof XDDFColorRgbBinary rgb) ? rgb.getValue() : new byte[]{0, 0, 0};
    }

    /**
     * Specifies the typeface, or name of the font that is to be used for this text run.
     *
     * @param typeface  the font to apply to this text run.
     * The value of {@code null} unsets the Typeface attribute from the underlying xml.
     *
     * @deprecated use {@link #setFontFamily(String, FontGroup)} instead
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public void setFontFamily(String typeface, byte charset, byte pitchAndFamily, boolean isSymbol){
        if(typeface == null){
            for (FontGroup group : FontGroup.values()) {
                unsetFont(group);
            }
        } else {
            XDDFFont font = getOrCreateFont(isSymbol ? FontGroup.SYMBOL : FontGroup.LATIN);
            font.setTypeface(typeface);
            if(charset != -1) font.setCharset(charset);
            if(pitchAndFamily != -1) font.setPitchFamily(pitchAndFamily);
        }
    }

    /**
     * @return  font family, falling back to the default font name
     */
    @Override
    public String getFontFamily(){
        String typeface = super.getFontFamily();
        return (typeface != null) ? typeface : XSSFFont.DEFAULT_FONT_NAME;
    }

    /**
     * @param fontSize font size in points
     * @deprecated use {@link #setFontSize(Double)} instead
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public void setFontSize(double fontSize) {
        setFontSize(Double.valueOf(fontSize));
    }

    /**
     * @param spacing character spacing in points
     * @deprecated use {@link #setCharacterSpacing(Double)} instead
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public void setCharacterSpacing(double spacing) {
        setCharacterSpacing(Double.valueOf(spacing));
    }

    /**
     * @return the character spacing in points, {@code 0} if it is not set
     */
    @Override
    public Double getCharacterSpacing() {
        Double spacing = super.getCharacterSpacing();
        return spacing == null ? 0.0 : spacing;
    }

    /**
     * @param bold whether the text is bold
     * @deprecated use {@link #setBold(Boolean)} instead
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public void setBold(boolean bold) {
        setBold(Boolean.valueOf(bold));
    }

    /**
     * @param italic whether the text is italic
     * @deprecated use {@link #setItalic(Boolean)} instead
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public void setItalic(boolean italic) {
        setItalic(Boolean.valueOf(italic));
    }

    /**
     * Specifies whether a run of text will be formatted as single strikethrough text.
     *
     * @param strike whether a run of text will be formatted as single strikethrough text.
     *
     * @deprecated prefer {@link #setStrikethrough(StrikeType)}
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public void setStrikethrough(boolean strike) {
        setStrikethrough(strike ? StrikeType.SINGLE_STRIKE : StrikeType.NO_STRIKE);
    }

    /**
     *  Set the baseline for both the superscript and subscript fonts.
     *  <p>
     *     The size is specified using a percentage.
     *     Positive values indicate superscript, negative values indicate subscript.
     *  </p>
     *
     * @param baselineOffset
     *
     * @deprecated prefer {@link #setBaseline(Double)}
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public void setBaselineOffset(double baselineOffset){
        // ¿¿¿ check for correctly applying MathUtil.safeDoubleToInt(baselineOffset * 1000 ???
        setBaseline(baselineOffset);
    }

    /**
     * Set whether the text in this run is formatted as superscript.
     * Default base line offset is 30%
     *
     * @deprecated prefer {@link #setSuperscript(Double)}
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public void setSuperscript(boolean flag){
        setSuperscript(flag ? 30.0 : null);
    }

    /**
     * Set whether the text in this run is formatted as subscript.
     * Default base line offset is -25%.
     *
     * @deprecated prefer {@link #setSubscript(Double)}
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public void setSubscript(boolean flag){
        setSubscript(flag ? -25.0 : null);
    }

    /**
     * @return whether a run of text will be formatted as a small caps, all caps or normal text.
     *
     * @deprecated prefer {@link #getCapitals()}
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public TextCap getTextCap() {
        return switch (getCapitals()) {
            case ALL -> TextCap.ALL;
            case SMALL -> TextCap.SMALL;
            default -> TextCap.NONE;
        };
    }

    /**
     * @param underline whether this run of text is formatted as underlined text
     *
     * @deprecated use {@link #setUnderline(UnderlineType)} instead
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public void setUnderline(boolean underline) {
        super.setUnderline(underline ? UnderlineType.SINGLE : UnderlineType.NONE);
    }

    protected CTTextCharacterProperties getRPr(){
        return getOrCreateProps();
    }

    /**
     * @return the containing paragraph
     * @deprecated use {@link #getParentParagraph()} instead
     */
    @Override
    @Deprecated
    @Removal(version = "8.0.0")
    public XSSFTextParagraph getParagraph() {
        return (XSSFTextParagraph) getParentParagraph();
    }

    @Override
    public String toString(){
        // the raw run text, without bullet characters or auto-numbering
        return "[" + getClass() + "]" + getRawText();
    }
}
