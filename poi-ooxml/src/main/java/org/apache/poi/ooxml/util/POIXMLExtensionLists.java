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
package org.apache.poi.ooxml.util;

import org.apache.poi.util.Internal;
import org.apache.xmlbeans.XmlCursor;
import org.apache.xmlbeans.XmlObject;

/**
 * Looks up what the extension lists of Office Open XML documents hold ({@code extLst}): the
 * elements that later versions of Office have added to the formats, each in an {@code ext}
 * element with the URI of the extension. The lists of WordprocessingML, SpreadsheetML,
 * PresentationML and DrawingML are of different types, but are laid out the same.
 *
 * @since 6.1.0
 */
@Internal
public final class POIXMLExtensionLists {
    private POIXMLExtensionLists() {
    }

    /**
     * Finds the first element of a type in an extension list.
     *
     * @param extLst the extension list, of whichever format, can be {@code null}
     * @param type the XML bean type of the element looked for, which is what an element is
     *        parsed as if Apache POI has the schema of its namespace
     * @param <T> the XML bean type
     * @return the first element of that type in an {@code ext} of the list, or {@code null}
     *         if there is none
     */
    public static <T extends XmlObject> T find(XmlObject extLst, Class<T> type) {
        if (extLst == null) {
            return null;
        }
        try (XmlCursor cursor = extLst.newCursor()) {
            if (!cursor.toFirstChild()) {
                return null;
            }
            do {
                // the cursor is on an ext element, or on something that should not be there
                cursor.push();
                if (cursor.toFirstChild()) {
                    do {
                        XmlObject object = cursor.getObject();
                        if (type.isInstance(object)) {
                            return type.cast(object);
                        }
                    } while (cursor.toNextSibling());
                }
                cursor.pop();
            } while (cursor.toNextSibling());
        }
        return null;
    }
}
