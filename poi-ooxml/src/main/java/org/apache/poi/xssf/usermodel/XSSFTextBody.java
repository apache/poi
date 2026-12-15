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

import java.util.List;

import org.apache.poi.hssf.util.HSSFColor;
import org.apache.poi.util.Beta;
import org.apache.poi.util.Internal;
import org.apache.poi.util.MathUtil;
import org.apache.poi.xddf.usermodel.XDDFColor;
import org.apache.poi.xddf.usermodel.XDDFPositiveFixedPercentage;
import org.apache.poi.xddf.usermodel.XDDFSolidFillProperties;
import org.apache.poi.xddf.usermodel.text.UnderlineType;
import org.apache.poi.xddf.usermodel.text.XDDFRunProperties;
import org.apache.poi.xddf.usermodel.text.XDDFTextBody;
import org.apache.poi.xddf.usermodel.text.XDDFTextParagraph;
import org.openxmlformats.schemas.drawingml.x2006.main.CTRegularTextRun;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextBody;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextCharacterProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextFont;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextParagraph;
import org.openxmlformats.schemas.drawingml.x2006.spreadsheetDrawing.CTShape;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTColor;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTRElt;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTRPrElt;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.STUnderlineValues;

/**
 * Text body of a XSSF shape, which creates XSSF text paragraphs.
 *
 * @since 6.1.0
 */
@Beta
public class XSSFTextBody extends XDDFTextBody {
    private final CTShape _ctShape;

    XSSFTextBody(XSSFSimpleShape parent, CTTextBody body) {
        super(parent, body);
        _ctShape = null;
    }

    @Internal
    XSSFTextBody(CTShape ctShape, CTTextBody body) {
        super(null, body);
        _ctShape = ctShape;
    }

    @Override
    protected XDDFTextParagraph newTextParagraph(CTTextParagraph paragraph) {
        if (getParentShape() instanceof XSSFSimpleShape shape) {
            return shape.newTextParagraph(paragraph);
        } else if (_ctShape != null) {
            return new XSSFTextParagraph(paragraph, _ctShape, this);
        }
        return super.newTextParagraph(paragraph);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<XSSFTextParagraph> getParagraphs() {
        return (List<XSSFTextParagraph>) (List<?>) super.getParagraphs();
    }

    @Override
    public XSSFTextParagraph getParagraph(int index) {
        return (XSSFTextParagraph) super.getParagraph(index);
    }

    @Override
    public XSSFTextParagraph addNewParagraph() {
        return (XSSFTextParagraph) super.addNewParagraph();
    }

    @Override
    public XSSFTextParagraph insertNewParagraph(int index) {
        return (XSSFTextParagraph) super.insertNewParagraph(index);
    }

    @Override
    public XSSFTextParagraph addNewParagraph(CTTextParagraph paragraph) {
        return (XSSFTextParagraph) super.addNewParagraph(paragraph);
    }

    @Override
    public XSSFTextRun setText(String text) {
        return (XSSFTextRun) super.setText(text);
    }

    @Override
    public XSSFTextRun appendText(String text, boolean newParagraph) {
        return (XSSFTextRun) super.appendText(text, newParagraph);
    }

    /**
     * Adds a new paragraph with the given plain text.
     *
     * @param text the text
     * @return the new paragraph
     */
    public XSSFTextParagraph addNewParagraph(String text) {
        XSSFTextParagraph p = addNewParagraph();
        p.addRegularRun(text);
        return p;
    }

    /**
     * Replaces the whole text with the given rich text string.
     *
     * @param str the rich text string
     * @return the new paragraph
     */
    public XSSFTextParagraph setText(XSSFRichTextString str) {
        CTTextParagraph p = buildParagraph(str);
        clearParagraphs();
        return addNewParagraph(p);
    }

    /**
     * Adds a new paragraph with the given rich text string.
     *
     * @param str the rich text string
     * @return the new paragraph
     */
    public XSSFTextParagraph addNewParagraph(XSSFRichTextString str) {
        return addNewParagraph(buildParagraph(str));
    }

    private CTTextParagraph buildParagraph(XSSFRichTextString str) {
        if (!(getParentShape() instanceof XSSFSimpleShape shape)) {
            throw new IllegalStateException("Rich text requires a shape-backed text body");
        }
        XSSFWorkbook wb = (XSSFWorkbook) shape.getDrawing().getParent().getParent();
        str.setStylesTableReference(wb.getStylesSource());

        CTTextParagraph p = CTTextParagraph.Factory.newInstance();
        if (str.numFormattingRuns() == 0) {
            CTRegularTextRun r = p.addNewR();
            CTTextCharacterProperties rPr = r.addNewRPr();
            rPr.setLang("en-US");
            rPr.setSz(1100);
            r.setT(str.getString());
        } else {
            for (CTRElt lt : str.getCTRst().getRArray()) {
                CTRPrElt ltPr = lt.getRPr();
                if (ltPr == null) {
                    ltPr = lt.addNewRPr();
                }

                CTRegularTextRun r = p.addNewR();
                CTTextCharacterProperties rPr = r.addNewRPr();
                rPr.setLang("en-US");

                applyAttributes(ltPr, rPr);

                r.setT(lt.getT());
            }
        }
        return p;
    }

    private static void applyAttributes(CTRPrElt pr, CTTextCharacterProperties rPr) {
        if (pr.sizeOfBArray() > 0) {
            rPr.setB(pr.getBArray(0).getVal());
        }
        if (pr.sizeOfUArray() > 0) {
            STUnderlineValues.Enum u1 = pr.getUArray(0).getVal();
            if (u1 == STUnderlineValues.SINGLE) {
                new XDDFRunProperties(rPr).setUnderline(UnderlineType.SINGLE);
            } else if (u1 == STUnderlineValues.DOUBLE) {
                new XDDFRunProperties(rPr).setUnderline(UnderlineType.DOUBLE);
            } else if (u1 == STUnderlineValues.NONE) {
                new XDDFRunProperties(rPr).setUnderline(UnderlineType.NONE);
            }
        }
        if (pr.sizeOfIArray() > 0) {
            rPr.setI(pr.getIArray(0).getVal());
        }

        if (pr.sizeOfRFontArray() > 0) {
            CTTextFont rFont = rPr.isSetLatin() ? rPr.getLatin() : rPr.addNewLatin();
            rFont.setTypeface(pr.getRFontArray(0).getVal());
        }

        if (pr.sizeOfSzArray() > 0) {
            int sz = MathUtil.safeDoubleToInt(pr.getSzArray(0).getVal() * 100);
            rPr.setSz(sz);
        }

        if (pr.sizeOfColorArray() > 0) {
            CTColor xlsColor = pr.getColorArray(0);
            byte[] rgb = null;
            if (xlsColor.isSetRgb()) {
                rgb = xlsColor.getRgb();
            } else if (xlsColor.isSetIndexed()) {
                HSSFColor indexed = HSSFColor.getIndexHash().get(Math.toIntExact(xlsColor.getIndexed()));
                if (indexed != null) {
                    rgb = new byte[] {
                        (byte) indexed.getTriplet()[0],
                        (byte) indexed.getTriplet()[1],
                        (byte) indexed.getTriplet()[2]
                    };
                }
            }
            if (rgb != null) {
                // the spreadsheet color is ARGB, while DrawingML expects RGB + an optional alpha transform
                int alpha = -1;
                if (rgb.length == 4) {
                    alpha = 0xFF & rgb[0];
                    rgb = new byte[]{rgb[1], rgb[2], rgb[3]};
                }
                XDDFSolidFillProperties fill = new XDDFSolidFillProperties(XDDFColor.from(rgb));
                if (alpha >= 0 && alpha < 255) {
                    XDDFPositiveFixedPercentage.of(fill.getXmlObject().getSrgbClr().addNewAlpha())
                        .setValue(alpha / 255.0d);
                }
                new XDDFRunProperties(rPr).setFillProperties(fill);
            }
        }
    }
}
