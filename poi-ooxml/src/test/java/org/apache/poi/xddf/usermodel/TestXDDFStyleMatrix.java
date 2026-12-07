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

package org.apache.poi.xddf.usermodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.drawingml.x2006.main.CTShapeStyle;
import org.openxmlformats.schemas.drawingml.x2006.main.CTStyleMatrix;

class TestXDDFStyleMatrix {

    @Test
    void testLineAndEffectStyles() {
        XDDFStyleMatrix matrix = XDDFStyleMatrix.of(CTStyleMatrix.Factory.newInstance());
        matrix.setName("Test Matrix");
        assertEquals("Test Matrix", matrix.getName());

        assertNull(matrix.getLineStyleList());
        XDDFLineStyleList lines = matrix.getOrCreateLineStyleList();
        assertEquals(0, lines.size());

        XDDFLineProperties line = lines.addLine();
        line.setWidth(1.5);
        assertEquals(1, lines.size());
        assertEquals(1.5, lines.getLine(0).getWidth());
        assertEquals(1, lines.getLines().size());

        matrix.getXmlObject().addNewEffectStyleLst().addNewEffectStyle();
        assertEquals(1, matrix.getEffectStyles().size());
        XDDFEffectStyle effect = matrix.getEffectStyle(0);
        assertNull(effect.getEffectList());
        assertNotNull(effect.getOrCreateEffectList().getOrCreateOuterShadow());
        assertNull(effect.getScene3D());
        assertNull(effect.getShape3D());
    }

    @Test
    void testShapeStyle() {
        XDDFShapeStyle style = XDDFShapeStyle.of(CTShapeStyle.Factory.newInstance());
        assertNull(style.getLineReference());
        assertNull(style.getFillReference());
        assertNull(style.getEffectReference());
        assertNull(style.getFontReference());

        XDDFStyleMatrixReference lineRef = style.getOrCreateLineReference();
        lineRef.setIndex(2);
        lineRef.setColor(XDDFColor.from(SchemeColor.ACCENT_1));
        assertEquals(2, style.getLineReference().getIndex());
        assertNotNull(style.getLineReference().getColor());

        assertEquals(0, style.getOrCreateFillReference().getIndex());
        assertEquals(0, style.getOrCreateEffectReference().getIndex());
        assertNotNull(style.getOrCreateFontReference());
        assertNotNull(style.getFontReference());
    }
}
