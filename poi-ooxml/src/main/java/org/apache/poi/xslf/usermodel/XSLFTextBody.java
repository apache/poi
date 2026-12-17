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
package org.apache.poi.xslf.usermodel;

import java.util.List;

import org.apache.poi.util.Beta;
import org.apache.poi.xddf.usermodel.text.XDDFTextBody;
import org.apache.poi.xddf.usermodel.text.XDDFTextParagraph;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextBody;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextParagraph;

/**
 * Text body of a XSLF shape, which creates XSLF text paragraphs.
 *
 * @since 6.1.0
 */
@Beta
public class XSLFTextBody extends XDDFTextBody {

    XSLFTextBody(XSLFTextShape parent, CTTextBody body) {
        super(parent, body);
    }

    @Override
    protected XDDFTextParagraph newTextParagraph(CTTextParagraph paragraph) {
        if (getParentShape() instanceof XSLFTextShape shape) {
            return shape.newTextParagraph(paragraph);
        }
        return super.newTextParagraph(paragraph);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<XSLFTextParagraph> getParagraphs() {
        return (List<XSLFTextParagraph>) (List<?>) super.getParagraphs();
    }

    @Override
    public XSLFTextParagraph getParagraph(int index) {
        return (XSLFTextParagraph) super.getParagraph(index);
    }

    @Override
    public XSLFTextParagraph addNewParagraph() {
        return (XSLFTextParagraph) super.addNewParagraph();
    }

    @Override
    public XSLFTextParagraph insertNewParagraph(int index) {
        return (XSLFTextParagraph) super.insertNewParagraph(index);
    }

    @Override
    public XSLFTextParagraph initializeEmptyBody() {
        return (XSLFTextParagraph) super.initializeEmptyBody();
    }

    @Override
    public XSLFTextParagraph addNewParagraph(CTTextParagraph paragraph) {
        return (XSLFTextParagraph) super.addNewParagraph(paragraph);
    }

    @Override
    public XSLFTextRun setText(String text) {
        return (XSLFTextRun) super.setText(text);
    }

    @Override
    public XSLFTextRun appendText(String text, boolean newParagraph) {
        return (XSLFTextRun) super.appendText(text, newParagraph);
    }
}
