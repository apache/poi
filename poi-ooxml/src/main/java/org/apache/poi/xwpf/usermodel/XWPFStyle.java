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

import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTRPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTStyle;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STStyleType;

public class XWPFStyle {

    protected XWPFStyles styles;
    private CTStyle ctStyle;

    public XWPFStyle(CTStyle style) {
        this(style, null);
    }

    public XWPFStyle(CTStyle style, XWPFStyles styles) {
        this.ctStyle = style;
        this.styles = styles;
    }

    /**
     * get StyleID of the style
     *
     * @return styleID        StyleID of the style
     */
    public String getStyleId() {
        return ctStyle.getStyleId();
    }

    /**
     * set styleID
     */
    public void setStyleId(String styleId) {
        ctStyle.setStyleId(styleId);
    }

    /**
     * get Type of the Style
     *
     * @return ctType
     */
    public STStyleType.Enum getType() {
        return ctStyle.getType();
    }

    /**
     * set styleType
     */
    public void setType(STStyleType.Enum type) {
        ctStyle.setType(type);
    }

    /**
     * set style
     */
    public void setStyle(CTStyle style) {
        this.ctStyle = style;
    }

    /**
     * get ctStyle
     *
     * @return ctStyle
     */
    public CTStyle getCTStyle() {
        return this.ctStyle;
    }

    /**
     * get styles
     *
     * @return styles        the styles to which this style belongs
     */
    public XWPFStyles getStyles() {
        return styles;
    }

    public String getBasisStyleID() {
        if (ctStyle.getBasedOn() != null)
            return ctStyle.getBasedOn().getVal();
        else
            return null;
    }


    /**
     * get StyleID of the linked Style
     */
    public String getLinkStyleID() {
        if (ctStyle.getLink() != null)
            return ctStyle.getLink().getVal();
        else
            return null;
    }

    /**
     * get StyleID of the next style
     */
    public String getNextStyleID() {
        if (ctStyle.getNext() != null)
            return ctStyle.getNext().getVal();
        else
            return null;
    }

    /**
     * Gets the run properties that this style gives: its own, those of the styles it is based
     * on where it has not its own, and those of the document defaults where none of them has.
     * The styles it is based on and the document defaults are only known if this style was
     * made with its {@link XWPFStyles}, as the styles of a document are.
     *
     * @return the run properties, as a new object that is not part of the document: changes
     *         to it change nothing
     * @see XWPFRun#getEffectiveRunProperties()
     * @since 6.1.0
     */
    public CTRPr getEffectiveRunProperties() {
        return XWPFStyleResolver.runProperties(this);
    }

    /**
     * Gets the paragraph properties that this style gives: its own, those of the styles it is
     * based on where it has not its own, and those of the document defaults where none of
     * them has.
     *
     * @return the paragraph properties, as a new object that is not part of the document:
     *         changes to it change nothing
     * @see XWPFParagraph#getEffectiveParagraphProperties()
     * @since 6.1.0
     */
    public CTPPr getEffectiveParagraphProperties() {
        return XWPFStyleResolver.paragraphProperties(this);
    }

    public String getName() {
        if (ctStyle.isSetName())
            return ctStyle.getName().getVal();
        return null;
    }

    /**
     * compares the names of the Styles
     */
    public boolean hasSameName(XWPFStyle compStyle) {
        CTStyle ctCompStyle = compStyle.getCTStyle();
        String name = ctCompStyle.getName().getVal();
        return name.equals(ctStyle.getName().getVal());
    }

}
