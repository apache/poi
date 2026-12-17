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

import java.util.Arrays;
import java.util.List;

import org.apache.poi.util.Beta;
import org.apache.poi.util.Internal;
import org.openxmlformats.schemas.drawingml.x2006.main.CTLineProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTLineStyleList;

/**
 * The line style list of a theme format scheme.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFLineStyleList {
    private final CTLineStyleList list;

    @Internal
    public XDDFLineStyleList(CTLineStyleList list) {
        this.list = list;
    }

    @Internal
    public static XDDFLineStyleList of(CTLineStyleList list) {
        return list == null ? null : new XDDFLineStyleList(list);
    }

    @Internal
    public CTLineStyleList getXmlObject() {
        return list;
    }

    public int size() {
        return list.sizeOfLnArray();
    }

    public XDDFLineProperties getLine(int index) {
        return new XDDFLineProperties(list.getLnArray(index));
    }

    public List<XDDFLineProperties> getLines() {
        return Arrays.stream(list.getLnArray()).map(XDDFLineProperties::new).toList();
    }

    public XDDFLineProperties addLine() {
        CTLineProperties line = list.addNewLn();
        return new XDDFLineProperties(line);
    }
}
