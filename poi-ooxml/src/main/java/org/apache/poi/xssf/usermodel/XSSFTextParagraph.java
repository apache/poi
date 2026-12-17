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
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import org.apache.poi.common.usermodel.fonts.FontGroup;
import org.apache.poi.ooxml.util.POIXMLUnits;
import org.apache.poi.util.Removal;
import org.apache.poi.util.Units;
import org.apache.poi.xddf.usermodel.XDDFColor;
import org.apache.poi.xddf.usermodel.XDDFColorRgbBinary;
import org.apache.poi.xddf.usermodel.XDDFPositiveFixedPercentage;
import org.apache.poi.xddf.usermodel.text.AutonumberScheme;
import org.apache.poi.xddf.usermodel.text.FontAlignment;
import org.apache.poi.xddf.usermodel.text.TextAlignment;
import org.apache.poi.xddf.usermodel.text.TextContainer;
import org.apache.poi.xddf.usermodel.text.XDDFBulletSizePercent;
import org.apache.poi.xddf.usermodel.text.XDDFBulletSizePoints;
import org.apache.poi.xddf.usermodel.text.XDDFBulletStyleAutoNumbered;
import org.apache.poi.xddf.usermodel.text.XDDFBulletStyleCharacter;
import org.apache.poi.xddf.usermodel.text.XDDFFont;
import org.apache.poi.xddf.usermodel.text.XDDFSpacing;
import org.apache.poi.xddf.usermodel.text.XDDFSpacingPercent;
import org.apache.poi.xddf.usermodel.text.XDDFSpacingPoints;
import org.apache.poi.xddf.usermodel.text.XDDFTabStop;
import org.apache.poi.xddf.usermodel.text.XDDFTextBody;
import org.apache.poi.xddf.usermodel.text.XDDFTextParagraph;
import org.apache.poi.xssf.model.ParagraphPropertyFetcher;
import org.openxmlformats.schemas.drawingml.x2006.main.CTRegularTextRun;
import org.openxmlformats.schemas.drawingml.x2006.main.CTSRgbColor;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextCharacterProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextField;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextLineBreak;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextParagraph;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextParagraphProperties;
import org.openxmlformats.schemas.drawingml.x2006.spreadsheetDrawing.CTShape;

/**
 * Represents a paragraph of text within the containing text body.
 * The paragraph is the highest level text separation mechanism.
 */
public class XSSFTextParagraph extends XDDFTextParagraph implements TextContainer, Iterable<XSSFTextRun>{
    private final CTShape _shape;
    private XSSFSimpleShape _xssfParentShape;

    XSSFTextParagraph(CTTextParagraph p, XSSFSimpleShape shape) {
        super(p, textBodyOf(shape));
        _shape = shape.getCTShape();
        _xssfParentShape = shape;
    }

    XSSFTextParagraph(CTTextParagraph p, CTShape ctShape) {
        this(p, ctShape, new XSSFTextBody(ctShape,
            ctShape.isSetTxBody() ? ctShape.getTxBody() : ctShape.addNewTxBody()));
    }

    XSSFTextParagraph(CTTextParagraph p, CTShape ctShape, XDDFTextBody body) {
        super(p, body);
        _shape = ctShape;
    }

    private static XDDFTextBody textBodyOf(XSSFSimpleShape shape) {
        XDDFTextBody body = shape.getTextBody();
        if (body != null) {
            return body;
        }
        CTShape ctShape = shape.getCTShape();
        return new XSSFTextBody(shape,
            ctShape.isSetTxBody() ? ctShape.getTxBody() : ctShape.addNewTxBody());
    }

    @SuppressWarnings("unchecked")
    public List<XSSFTextRun> getTextRuns() {
        return Collections.unmodifiableList((List<XSSFTextRun>)(List<?>) _runs);
    }

    public Iterator<XSSFTextRun> iterator() {
        return getTextRuns().iterator();
    }

    /**
     * Add a new run of text
     *
     * @return a new run of text
     *
     * @deprecated prefer {@link #addRegularRun(String)}
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public XSSFTextRun addNewTextRun() {
        return addRegularRun("");
    }

    /**
     * @return the shape containing this paragraph
     */
    public XSSFSimpleShape getParentShape() {
        if (_xssfParentShape == null && _shape != null) {
            // internal, shape-less text bodies only provide the CTShape
            _xssfParentShape = new XSSFSimpleShape(null, _shape);
        }
        return _xssfParentShape;
    }

    /**
     * @since 6.1.0
     */
    public XSSFTextRun addRegularRun(String text) {
        return super.appendRegularRun(text);
    }

    /**
     * Insert a line break
     *
     * @return text run representing this line break ('\n')
     */
    public XSSFTextRun addLineBreak() {
        return super.appendLineBreak();
    }

    @Override
    protected XSSFTextRun newTextRun(CTRegularTextRun run) {
        return new XSSFTextRun(run, this);
    }

    @Override
    protected XSSFTextRun newTextRun(CTTextField run) {
        return new XSSFTextRun(run, this);
    }

    @Override
    protected XSSFTextRun newTextRun(CTTextLineBreak run) {
        return new XSSFTextRun(run, this);
    }

    /**
     * Returns the alignment that is applied to the paragraph.
     *
     * If this attribute is omitted, then a value of left is implied.
     * @return alignment that is applied to the paragraph
     * @deprecated prefer {@link #getTextAlignment()}
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public TextAlign getTextAlign() {
        TextAlignment alignment = getTextAlignment();
        return alignment == null ? TextAlign.LEFT : TextAlign.legacy(alignment);
    }

    /**
     * Specifies the alignment that is to be applied to the paragraph.
     * Possible values for this include left, right, centered, justified and distributed,
     * see {@link org.apache.poi.xssf.usermodel.TextAlign}.
     *
     * @param align text align
     * @deprecated prefer {@link #setTextAlignment(TextAlignment)}
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public void setTextAlign(TextAlign align) {
        setTextAlignment(TextAlign.modernize(align));
    }

    /**
     * Returns where vertically on a line of text the actual words are positioned. This deals
     * with vertical placement of the characters with respect to the baselines.
     *
     * If this attribute is omitted, then a value of baseline is implied.
     * @return alignment that is applied to the paragraph
     */
    public TextFontAlign getTextFontAlign() {
        ParagraphPropertyFetcher<TextFontAlign> fetcher = new ParagraphPropertyFetcher<TextFontAlign>(getLevel()) {
            public boolean fetch(CTTextParagraphProperties props) {
                if (props.isSetFontAlgn()) {
                    TextFontAlign val = TextFontAlign.values()[props.getFontAlgn().intValue() - 1];
                    setValue(val);
                    return true;
                }
                return false;
            }
        };
        fetchParagraphProperty(fetcher);
        return fetcher.getValue() == null ? TextFontAlign.BASELINE : fetcher.getValue();
    }

    /**
     * Determines where vertically on a line of text the actual words are positioned. This deals
     * with vertical placement of the characters with respect to the baselines. For instance
     * having text anchored to the top baseline, anchored to the bottom baseline, centered in
     * between, etc.
     *
     * @param align text font align
     */
    public void setTextFontAlign(TextFontAlign align) {
        CTTextParagraphProperties pr = _p.isSetPPr() ? _p.getPPr() : _p.addNewPPr();
        if (align == null) {
            if (pr.isSetFontAlgn()) pr.unsetFontAlgn();
        } else {
            pr.setFontAlgn((switch (align) {
                case AUTO -> FontAlignment.AUTOMATIC;
                case TOP -> FontAlignment.TOP;
                case CENTER -> FontAlignment.CENTER;
                case BASELINE -> FontAlignment.BASELINE;
                case BOTTOM -> FontAlignment.BOTTOM;
            }).toOoxml());
        }
    }

    public void setBulletFont(String typeface) {
        super.setDrawingBulletFont(
            new XDDFFont(FontGroup.SYMBOL, typeface, null, null, null)
        );
    }

    public void setBulletCharacter(String str) {
        super.setDrawingBulletStyle(new XDDFBulletStyleCharacter(str));
    }

    /**
     *
     * @return the color of bullet characters within a given paragraph.
     * A <code>null</code> value means to use the text font color.
     */
    public Color getBulletFontColor() {
        ParagraphPropertyFetcher<Color> fetcher = new ParagraphPropertyFetcher<Color>(getLevel()) {
            public boolean fetch(CTTextParagraphProperties props) {
                if (props.isSetBuClr()) {
                    if (props.getBuClr().isSetSrgbClr()) {
                        CTSRgbColor clr = props.getBuClr().getSrgbClr();
                        byte[] rgb = clr.getVal();
                        if (rgb == null) {
                            setValue(null);
                        } else if (rgb.length == 3) {
                            Color color = new Color(0xFF & rgb[0], 0xFF & rgb[1], 0xFF & rgb[2]);
                            double alpha = 1.0;
                            for (var percentage : clr.getAlphaArray()) {
                                alpha *= XDDFPositiveFixedPercentage.of(percentage).getValue();
                            }
                            if (alpha < 1.0) {
                                color = new Color(color.getRed(), color.getGreen(), color.getBlue(),
                                    Math.max(0, Math.min(255, (int) Math.round(alpha * 255d))));
                            }
                            setValue(color);
                        } else {
                            // legacy ARGB value, with the alpha as leading byte
                            setValue(new Color(0xFF & rgb[1], 0xFF & rgb[2], 0xFF & rgb[3], 0xFF & rgb[0]));
                        }
                        return true;
                    }
                }
                return false;
            }
        };
        fetchParagraphProperty(fetcher);
        return fetcher.getValue();
    }

    /**
     * Set the color to be used on bullet characters within a given paragraph.
     *
     * @param color the bullet color
     * @deprecated use {@link XDDFTextParagraph#setBulletFontColor(Color)} instead
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public void setBulletFontColor(Color color) {
        super.setBulletFontColor(color);
    }

    /**
     * @return the color of bullet characters within a given paragraph.
     * A <code>null</code> value means to use the text font color.
     *
     * @deprecated use {@link #getBulletColor()} instead
     * @since 5.5.0
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public byte[] getBulletFontColorAsBytes() {
        XDDFColor color = getBulletColor();
        return (color instanceof XDDFColorRgbBinary rgb) ? rgb.getValue() : null;
    }

    /**
     * Set the color to be used on bullet characters within a given paragraph.
     *
     * @param colorArray the bullet color (as byte array)
     *
     * @deprecated use {@link #setBulletColor(XDDFColor)} instead
     * @since 5.5.0
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public void setBulletFontColor(byte[] colorArray) {
        setBulletColor(colorArray == null ? null : XDDFColor.from(colorArray));
    }

    /**
     * Returns the bullet size that is to be used within a paragraph.
     * This may be specified in two different ways, percentage spacing and font point spacing:
     * <p>
     * If bulletSize &gt;= 0, then bulletSize is a percentage of the font size.
     * If bulletSize &lt; 0, then it specifies the size in points
     * </p>
     *
     * @return the bullet size
     */
    public double getBulletFontSize() {
        ParagraphPropertyFetcher<Double> fetcher = new ParagraphPropertyFetcher<Double>(getLevel()) {
            public boolean fetch(CTTextParagraphProperties props) {
                if (props.isSetBuSzPct()) {
                    setValue(POIXMLUnits.parsePercent(props.getBuSzPct().xgetVal()) * 0.001);
                    return true;
                }
                if (props.isSetBuSzPts()) {
                    setValue( - props.getBuSzPts().getVal() * 0.01);
                    return true;
                }
                return false;
            }
        };
        fetchParagraphProperty(fetcher);
        return fetcher.getValue() == null ? 100 : fetcher.getValue();
    }

    /**
     * Sets the bullet size that is to be used within a paragraph.
     * This may be specified in two different ways, percentage spacing and font point spacing:
     * <p>
     * If bulletSize &gt;= 0, then bulletSize is a percentage of the font size.
     * If bulletSize &lt; 0, then it specifies the size in points
     * </p>
     */
    public void setBulletFontSize(double bulletSize) {
        if (bulletSize >= 0) {
            // percentage
            getOrCreateBulletProperties().setBulletSize(new XDDFBulletSizePercent(bulletSize));
        } else {
            // points
            getOrCreateBulletProperties().setBulletSize(new XDDFBulletSizePoints(-bulletSize));
        }
    }

    /**
     * Specifies the indent size that will be applied to the first line of text in the paragraph.
     *
     * @param value the indent in points, -1 to unset indent and use the default of 0.
     * @deprecated use {@link #setIndentation(Double)} instead
     */ 
    @Deprecated
    @Removal(version = "8.0.0")
    public void setIndent(double value) {
        if (value == -1) {
            super.setIndentation(null);
        } else {
            super.setIndentation(value);
        }
    }

    /**
     *
     * @return the indent applied to the first line of text in the paragraph.
     */
    public double getIndent() {
        ParagraphPropertyFetcher<Double> fetcher = new ParagraphPropertyFetcher<Double>(getLevel()) {
            public boolean fetch(CTTextParagraphProperties props) {
                if (props.isSetIndent()) {
                    setValue(Units.toPoints(props.getIndent()));
                    return true;
                }
                return false;
            }
        };
        fetchParagraphProperty(fetcher);

        return fetcher.getValue() == null ? 0 : fetcher.getValue();
    }

    /**
     * Specifies the left margin of the paragraph. This is specified in addition to the text body
     * inset and applies only to this text paragraph. That is the text body inset and the LeftMargin
     * attributes are additive with respect to the text position.
     *
     * @param value the left margin of the paragraph, -1 to clear the margin and use the default of 0.
     * @deprecated use {@link #setMarginLeft(Double)} instead
     */ 
    @Deprecated
    @Removal(version = "8.0.0")
    public void setLeftMargin(double value) {
        if (value == -1) {
            super.setMarginLeft(null);
        } else {
            super.setMarginLeft(value);
        }
    }

    /**
     * Specifies the right margin of the paragraph. This is specified in addition to the text body
     * inset and applies only to this text paragraph. That is the text body inset and the marR
     * attributes are additive with respect to the text position.
     *
     * @param value the right margin of the paragraph, -1 to clear the margin and use the default of 0.
     * @deprecated use {@link #setMarginRight(Double)} instead
     */ 
    @Deprecated
    @Removal(version = "8.0.0")
    public void setRightMargin(double value) {
        if (value == -1) {
            super.setMarginRight(null);
        } else {
            super.setMarginRight(value);
        }
    }

    public double getTabStop(final int idx) {
        ParagraphPropertyFetcher<Double> fetcher = new ParagraphPropertyFetcher<Double>(getLevel()) {
            public boolean fetch(CTTextParagraphProperties props) {
                if (props.isSetTabLst()) {
                    var tabStops = props.getTabLst();
                    if (idx < tabStops.sizeOfTabArray() ) {
                        Double pos = XDDFTabStop.of(tabStops.getTabArray(idx)).getPosition();
                        setValue(pos == null ? 0d : pos);
                        return true;
                    }
                }
                return false;
            }
        };
        fetchParagraphProperty(fetcher);
        return fetcher.getValue() == null ? 0. : fetcher.getValue();
    }
    /**
     * Add a single tab stop to be used on a line of text when there are one or more tab characters
     * present within the text.
     *
     * @param value the position of the tab stop relative to the left margin
     */
    public void addTabStop(double value) {
        CTTextParagraphProperties pr = _p.isSetPPr() ? _p.getPPr() : _p.addNewPPr();
        var tabStops = pr.isSetTabLst() ? pr.getTabLst() : pr.addNewTabLst();
        XDDFTabStop.of(tabStops.addNewTab()).setPosition(value);
    }

    /**
     * Set the amount of vertical white space that will be present before the paragraph.
     * This space is specified in either percentage or points:
     * <p>
     * If spaceBefore &gt;= 0, then space is a percentage of normal line height.
     * If spaceBefore &lt; 0, the absolute value of linespacing is the spacing in points
     * </p>
     * Examples:
     * <pre><code>
     *      // The paragraph will be formatted to have a spacing before the paragraph text.
     *      // The spacing will be 200% of the size of the largest text on each line
     *      paragraph.setSpaceBefore(200);
     *
     *      // The spacing will be a size of 48 points
     *      paragraph.setSpaceBefore(-48.0);
     * </code></pre>
     *
     * @param spaceBefore the vertical white space before the paragraph.
     * @deprecated use {@link #setSpaceBeforePoints(Double)} or {@link #setSpaceBeforePercent(Double)} instead
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public void setSpaceBefore(double spaceBefore) {
        if (spaceBefore >= 0) {
            setSpaceBeforePercent(spaceBefore);
        } else {
            setSpaceBeforePoints(-spaceBefore);
        }
    }

    /**
     * The amount of vertical white space before the paragraph
     * This may be specified in two different ways, percentage spacing and font point spacing:
     * <p>
     * If spaceBefore &gt;= 0, then space is a percentage of normal line height.
     * If spaceBefore &lt; 0, the absolute value of linespacing is the spacing in points
     * </p>
     *
     * @return the vertical white space before the paragraph
     */
    public Double getSpaceBefore() {
        ParagraphPropertyFetcher<Double> fetcher = new ParagraphPropertyFetcher<Double>(getLevel()) {
            public boolean fetch(CTTextParagraphProperties props) {
                if (props.isSetSpcBef()) {
                    XDDFSpacing spc = XDDFSpacing.of(props.getSpcBef());

                    if (spc instanceof XDDFSpacingPercent pct) setValue(pct.getPercent());
                    else if (spc instanceof XDDFSpacingPoints pts) setValue(-pts.getPoints());
                    return true;
                }
                return false;
            }
        };
        fetchParagraphProperty(fetcher);

        return fetcher.getValue() == null ? 0 : fetcher.getValue();
    }

    /**
     * Set the amount of vertical white space that will be present after the paragraph.
     * This space is specified in either percentage or points:
     * <p>
     * If spaceAfter &gt;= 0, then space is a percentage of normal line height.
     * If spaceAfter &lt; 0, the absolute value of linespacing is the spacing in points
     * </p>
     * Examples:
     * <pre><code>
     *      // The paragraph will be formatted to have a spacing after the paragraph text.
     *      // The spacing will be 200% of the size of the largest text on each line
     *      paragraph.setSpaceAfter(200);
     *
     *      // The spacing will be a size of 48 points
     *      paragraph.setSpaceAfter(-48.0);
     * </code></pre>
     *
     * @param spaceAfter the vertical white space after the paragraph.
     * @deprecated use {@link #setSpaceAfterPoints(Double)} or {@link #setSpaceAfterPercent(Double)} instead
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public void setSpaceAfter(double spaceAfter) {
        if (spaceAfter >= 0) {
            setSpaceAfterPercent(spaceAfter);
        } else {
            setSpaceAfterPoints(-spaceAfter);
        }
    }

    /**
     * The amount of vertical white space after the paragraph
     * This may be specified in two different ways, percentage spacing and font point spacing:
     * <p>
     * If spaceBefore &gt;= 0, then space is a percentage of normal line height.
     * If spaceBefore &lt; 0, the absolute value of linespacing is the spacing in points
     * </p>
     *
     * @return the vertical white space after the paragraph
     */
    public Double getSpaceAfter() {
        ParagraphPropertyFetcher<Double> fetcher = new ParagraphPropertyFetcher<Double>(getLevel()) {
            public boolean fetch(CTTextParagraphProperties props) {
                if (props.isSetSpcAft()) {
                    XDDFSpacing spc = XDDFSpacing.of(props.getSpcAft());

                    if (spc instanceof XDDFSpacingPercent pct) setValue(pct.getPercent());
                    else if (spc instanceof XDDFSpacingPoints pts) setValue(-pts.getPoints());
                    return true;
                }
                return false;
            }
        };
        fetchParagraphProperty(fetcher);
        return fetcher.getValue() == null ? 0 : fetcher.getValue();
    }

    /**
     * Specifies the particular level text properties that this paragraph will follow.
     * The value for this attribute formats the text according to the corresponding level
     * paragraph properties defined in the list of styles associated with the body of text
     * that this paragraph belongs to (therefore in the parent shape).
     * <p>
     * Note that the closest properties object to the text is used, therefore if there is
     * a conflict between the text paragraph properties and the list style properties for
     * this level then the text paragraph properties will take precedence.
     * </p>
     *
     * @param level the level (0 ... 4)
     * @deprecated use {@link #setIndentLevel(int)} or {@link #setIndentationLevel(Integer)} instead
     */
    @Deprecated
    @Removal(version = "8.0.0")
    public void setLevel(int level) {
        setIndentLevel(level);
    }

    /**
     * Returns the level of text properties that this paragraph will follow.
     *
     * @return the text level of this paragraph (0-based). Default is 0.
     */
    public int getLevel() {
        CTTextParagraphProperties pr = _p.getPPr();
        if (pr == null) return 0;

        return pr.getLvl();
    }


    /**
     * Returns whether this paragraph has bullets
     */
    public boolean isBullet() {
        ParagraphPropertyFetcher<Boolean> fetcher = new ParagraphPropertyFetcher<Boolean>(getLevel()) {
            public boolean fetch(CTTextParagraphProperties props) {
                if (props.isSetBuNone()) {
                    setValue(false);
                    return true;
                }
                if (props.isSetBuFont()) {
                    if (props.isSetBuChar() || props.isSetBuAutoNum()) {
                        setValue(true);
                        return true;
                    } /*else {
                        // Excel treats text with buFont but no char/autonum
                        //  as not bulleted
                        // Possibly the font is just used if bullets turned on again?
                    }*/
                }
                return false;
            }
        };
        fetchParagraphProperty(fetcher);
        return fetcher.getValue() == null ? false : fetcher.getValue();
    }

    /**
     * Set or unset this paragraph as a bullet point
     *
     * @param flag whether text in this paragraph has bullets
     */
    public void setBullet(boolean flag) {
        if (isBullet() == flag) return;

        CTTextParagraphProperties pr = _p.isSetPPr() ? _p.getPPr() : _p.addNewPPr();
        if (!flag) {
            pr.addNewBuNone();

            if (pr.isSetBuAutoNum()) pr.unsetBuAutoNum();
            if (pr.isSetBuBlip()) pr.unsetBuBlip();
            if (pr.isSetBuChar()) pr.unsetBuChar();
            if (pr.isSetBuClr()) pr.unsetBuClr();
            if (pr.isSetBuClrTx()) pr.unsetBuClrTx();
            if (pr.isSetBuFont()) pr.unsetBuFont();
            if (pr.isSetBuFontTx()) pr.unsetBuFontTx();
            if (pr.isSetBuSzPct()) pr.unsetBuSzPct();
            if (pr.isSetBuSzPts()) pr.unsetBuSzPts();
            if (pr.isSetBuSzTx()) pr.unsetBuSzTx();
        } else {
            if (pr.isSetBuNone()) pr.unsetBuNone();
            if (!pr.isSetBuFont()) pr.addNewBuFont().setTypeface("Arial");
            if (!pr.isSetBuAutoNum()) pr.addNewBuChar().setChar("\u2022");
        }
    }

    /**
     * Set this paragraph as an automatic numbered bullet point
     *
     * @param scheme type of auto-numbering
     * @param startAt the number that will start number for a given sequence of automatically
     *        numbered bullets (1-based).
     */
    public void setBullet(ListAutoNumber scheme, int startAt) {
        if (startAt < 1) throw new IllegalArgumentException("Start Number must be greater or equal that 1") ;
        CTTextParagraphProperties pr = _p.isSetPPr() ? _p.getPPr() : _p.addNewPPr();
        XDDFBulletStyleAutoNumbered lst = getOrCreateBulletProperties().getOrCreateAutoNumbered();
        lst.setType(AutonumberScheme.fromOoxmlId(scheme.ordinal() + 1));
        lst.setStartAt(startAt);

        if (!pr.isSetBuFont()) pr.addNewBuFont().setTypeface("Arial");
        if (pr.isSetBuNone()) pr.unsetBuNone();
        // remove these elements if present as it results in invalid content when opening in Excel.
        if (pr.isSetBuBlip()) pr.unsetBuBlip();
        if (pr.isSetBuChar()) pr.unsetBuChar();
    }

    /**
     * Set this paragraph as an automatic numbered bullet point
     *
     * @param scheme type of auto-numbering
     */
    public void setBullet(ListAutoNumber scheme) {
        CTTextParagraphProperties pr = _p.isSetPPr() ? _p.getPPr() : _p.addNewPPr();
        XDDFBulletStyleAutoNumbered lst = getOrCreateBulletProperties().getOrCreateAutoNumbered();
        lst.setType(AutonumberScheme.fromOoxmlId(scheme.ordinal() + 1));

        if (!pr.isSetBuFont()) pr.addNewBuFont().setTypeface("Arial");
        if (pr.isSetBuNone()) pr.unsetBuNone();
        // remove these elements if present as it results in invalid content when opening in Excel.
        if (pr.isSetBuBlip()) pr.unsetBuBlip();
        if (pr.isSetBuChar()) pr.unsetBuChar();
    }

    /**
     * Returns whether this paragraph has automatic numbered bullets
     */
    public boolean isBulletAutoNumber() {
        ParagraphPropertyFetcher<Boolean> fetcher = new ParagraphPropertyFetcher<Boolean>(getLevel()) {
            public boolean fetch(CTTextParagraphProperties props) {
                if (props.isSetBuAutoNum()) {
                    setValue(true);
                    return true;
                }
                return false;
            }
        };
        fetchParagraphProperty(fetcher);
        return fetcher.getValue() == null ? false : fetcher.getValue();
    }

    /**
     * Returns the starting number if this paragraph has automatic numbered bullets, otherwise returns 0
     */
    public int getBulletAutoNumberStart() {
        ParagraphPropertyFetcher<Integer> fetcher = new ParagraphPropertyFetcher<Integer>(getLevel()) {
            public boolean fetch(CTTextParagraphProperties props) {
                if (props.isSetBuAutoNum() && props.getBuAutoNum().isSetStartAt()) {
                    setValue(props.getBuAutoNum().getStartAt());
                    return true;
                }
                return false;
            }
        };
        fetchParagraphProperty(fetcher);
        return fetcher.getValue() == null ? 0 : fetcher.getValue();
    }

    /**
     * Returns the auto number scheme if this paragraph has automatic numbered bullets, otherwise returns ListAutoNumber.ARABIC_PLAIN
     */
    public ListAutoNumber getBulletAutoNumberScheme() {
        ParagraphPropertyFetcher<ListAutoNumber> fetcher = new ParagraphPropertyFetcher<ListAutoNumber>(getLevel()) {
            public boolean fetch(CTTextParagraphProperties props) {
                if (props.isSetBuAutoNum() && props.getBuAutoNum().getType() != null) {
                    int typeIdx = props.getBuAutoNum().getType().intValue() - 1;
                    ListAutoNumber[] values = ListAutoNumber.values();
                    if (typeIdx >= 0 && typeIdx < values.length) {
                        setValue(values[typeIdx]);
                    } else {
                        // Fallback handling: use the default format when the value is out of range
                        setValue(ListAutoNumber.ARABIC_PLAIN);
                    }
                    return true;
                }
                return false;
            }
        };
        fetchParagraphProperty(fetcher);

        // Note: documentation does not define a default, return ListAutoNumber.ARABIC_PLAIN (1,2,3...)
        return fetcher.getValue() == null ? ListAutoNumber.ARABIC_PLAIN : fetcher.getValue();
    }


    @SuppressWarnings("rawtypes")
    private boolean fetchParagraphProperty(ParagraphPropertyFetcher visitor) {
        boolean ok = false;

        if (_p.isSetPPr()) ok = visitor.fetch(_p.getPPr());

        if (!ok) {
            ok = visitor.fetch(_shape);
        }

        return ok;
    }


    /** @deprecated use {@link #getBulletFontName()} or {@link #getDrawingBulletFont()} */
    @Deprecated
    @Removal(version = "8.0.0")
    public String getBulletFont() { return getBulletFontName(); }

    /** @deprecated use {@link #setLineSpacing(Double)} */
    @Deprecated
    @Removal(version = "8.0.0")
    public void setLineSpacing(double lineSpacing) { super.setLineSpacing(Double.valueOf(lineSpacing)); }

    @Override
    public String toString() {
        return "[" + getClass() + "]" + getText();
    }

    @Override
    public <R> Optional<R> findDefinedParagraphProperty(Predicate<CTTextParagraphProperties> isSet,
            Function<CTTextParagraphProperties, R> getter) {
        // only required for the compiler not to fail
        return super.findDefinedParagraphProperty(isSet, getter);
    }

    @Override
    public <R> Optional<R> findDefinedRunProperty(Predicate<CTTextCharacterProperties> isSet,
            Function<CTTextCharacterProperties, R> getter) {
        // only required for the compiler not to fail
        return super.findDefinedRunProperty(isSet, getter);
    }
}
