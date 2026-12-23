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

package org.apache.poi.hpsf.basic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;

import org.apache.poi.hpsf.CustomProperties;
import org.apache.poi.hpsf.CustomProperty;
import org.apache.poi.hpsf.DocumentSummaryInformation;
import org.apache.poi.hpsf.Property;
import org.apache.poi.hpsf.PropertySetFactory;
import org.apache.poi.hpsf.Variant;
import org.junit.jupiter.api.Test;

final class TestCustomProperties {

    @Test
    void clearRemovesTheNames() {
        CustomProperties props = new CustomProperties();
        props.put("Secret", "x");
        props.clear();

        assertTrue(props.isEmpty());
        assertTrue(props.keySet().isEmpty());
        assertTrue(props.nameSet().isEmpty());
        assertTrue(props.idSet().isEmpty());
        assertFalse(props.containsKey("Secret"));
        assertNull(props.get("Secret"));
    }

    @Test
    void clearedNamesAreNotWritten() throws Exception {
        CustomProperties props = new CustomProperties();
        props.put("Secret", "x");
        assertTrue(write(props).contains("Secret"));

        props.clear();
        props.put("New", "n");
        String written = write(props);
        assertFalse(written.contains("Secret"));

        DocumentSummaryInformation dsi = new DocumentSummaryInformation(
                new ByteArrayInputStream(written.getBytes(StandardCharsets.ISO_8859_1)));
        CustomProperties read = dsi.getCustomProperties();
        assertNotNull(read);
        assertEquals(Collections.singleton("New"), read.keySet());
        assertEquals("n", read.get("New"));
    }

    private static String write(CustomProperties props) throws Exception {
        DocumentSummaryInformation dsi = PropertySetFactory.newDocumentSummaryInformation();
        dsi.setCustomProperties(props);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        dsi.write(out);
        return new String(out.toByteArray(), StandardCharsets.ISO_8859_1);
    }

    @Test
    void putReturnsThePreviousProperty() {
        CustomProperties props = new CustomProperties();
        assertNull(props.put("A", "first"));

        Object previous = props.put("A", "second");
        assertEquals("first", ((CustomProperty) previous).getValue());

        // the same name with another ID
        CustomProperty third = new CustomProperty(new Property(1000, Variant.VT_LPSTR, "third"), "A");
        assertEquals("second", props.put("A", third).getValue());
        assertEquals(1, props.size());
        assertEquals("third", props.get("A"));
    }
}
