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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextBody;

class TestXDDFTextBody {

    @Test
    void testSetTextInitializesBodyProperties() {
        CTTextBody ctBody = CTTextBody.Factory.newInstance();
        XDDFTextBody body = new XDDFTextBody(null, ctBody);
        assertNull(ctBody.getBodyPr());

        body.setText("x");

        assertNotNull(ctBody.getBodyPr());
        assertEquals("x", body.getText());
    }

    @Test
    void testAddNewParagraphInitializesBodyProperties() {
        CTTextBody ctBody = CTTextBody.Factory.newInstance();
        XDDFTextBody body = new XDDFTextBody(null, ctBody);

        body.addNewParagraph();

        assertNotNull(ctBody.getBodyPr());
        assertEquals(1, ctBody.sizeOfPArray());
    }

    @Test
    void testInsertNewParagraphSynchronizesCache() {
        CTTextBody ctBody = CTTextBody.Factory.newInstance();
        ctBody.addNewBodyPr();
        ctBody.addNewP().addNewR().setT("first");
        ctBody.addNewP().addNewR().setT("second");
        XDDFTextBody body = new XDDFTextBody(null, ctBody);

        // the paragraph cache is still empty at this point
        XDDFTextParagraph inserted = body.insertNewParagraph(1);

        assertEquals(3, ctBody.sizeOfPArray());
        assertEquals(3, body.getParagraphs().size());
        assertSame(inserted, body.getParagraph(1));
        assertEquals("first", body.getParagraph(0).getText());
        assertEquals("second", body.getParagraph(2).getText());
    }
}
