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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.drawingml.x2006.main.CTGraphicalObject;
import org.openxmlformats.schemas.drawingml.x2006.main.CTNonVisualDrawingProps;
import org.openxmlformats.schemas.drawingml.x2006.main.CTOfficeArtExtension;

class TestXDDFGraphicModel {

    @Test
    void testGraphicalObject() {
        XDDFGraphicalObject graphic = XDDFGraphicalObject.of(CTGraphicalObject.Factory.newInstance());
        assertNull(graphic.getGraphicData());

        XDDFGraphicalObjectData data = graphic.getOrCreateGraphicData();
        data.setUri("http://example.com");
        assertEquals("http://example.com", data.getUri());
        assertEquals("http://example.com", graphic.getGraphicData().getUri());
        assertEquals(0, data.selectChildren(javax.xml.namespace.QName.valueOf("a:test")).length);
    }

    @Test
    void testNonVisualDrawingProps() {
        XDDFNonVisualDrawingProps props =
            XDDFNonVisualDrawingProps.of(CTNonVisualDrawingProps.Factory.newInstance());

        props.setId(42);
        props.setName("Shape 42");
        assertEquals(42, props.getId());
        assertEquals("Shape 42", props.getName());

        assertNull(props.getDescription());
        props.setDescription("description");
        assertEquals("description", props.getDescription());
        props.setDescription(null);
        assertNull(props.getDescription());

        assertNull(props.isHidden());
        props.setHidden(true);
        assertEquals(Boolean.TRUE, props.isHidden());
        props.setHidden(null);
        assertNull(props.isHidden());

        assertNull(props.getTitle());
        props.setTitle("title");
        assertEquals("title", props.getTitle());

        assertFalse(props.isSetHyperlinkClick());
        assertNotNull(props.getOrCreateHyperlinkClick());
        assertTrue(props.isSetHyperlinkClick());

        assertNull(props.getExtensionList());
        XDDFOfficeArtExtension extension = props.getOrCreateExtensionList().addExtension();
        extension.setUri("{00000000-0000-0000-0000-000000000001}");
        assertNotNull(props.getExtensionList());
    }

    @Test
    void testOfficeArtExtension() {
        XDDFOfficeArtExtension extension =
            XDDFOfficeArtExtension.of(CTOfficeArtExtension.Factory.newInstance());
        extension.setUri("{00000000-0000-0000-0000-000000000002}");
        assertEquals("{00000000-0000-0000-0000-000000000002}", extension.getUri());
    }
}
