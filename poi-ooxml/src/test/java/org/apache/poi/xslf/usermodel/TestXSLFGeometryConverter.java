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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.apache.poi.sl.draw.geom.CustomGeometry;
import org.apache.poi.sl.draw.geom.PathIf;
import org.apache.poi.sl.usermodel.PaintStyle;
import org.apache.poi.xddf.usermodel.PathFillMode;
import org.apache.poi.xddf.usermodel.XDDFCustomGeometry2D;
import org.apache.poi.xddf.usermodel.XDDFPath;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.drawingml.x2006.main.CTCustomGeometry2D;

class TestXSLFGeometryConverter {

    @Test
    void testUnsetPathFillDefaultsToNormal() {
        XDDFCustomGeometry2D geom = XDDFCustomGeometry2D.of(CTCustomGeometry2D.Factory.newInstance());
        XDDFPath path = geom.addNewPath();
        path.addMoveTo();
        path.addLineTo();

        CustomGeometry cg = XSLFGeometryConverter.convert(geom);
        PathIf converted = cg.iterator().next();
        // the fill attribute defaults to "norm"
        assertEquals(PaintStyle.PaintModifier.NORM, converted.getFill());
        assertTrue(converted.isFilled());
    }

    @Test
    void testExplicitPathFill() {
        XDDFCustomGeometry2D geom = XDDFCustomGeometry2D.of(CTCustomGeometry2D.Factory.newInstance());
        XDDFPath path = geom.addNewPath();
        path.setFill(PathFillMode.NONE);

        CustomGeometry cg = XSLFGeometryConverter.convert(geom);
        PathIf converted = cg.iterator().next();
        assertEquals(PaintStyle.PaintModifier.NONE, converted.getFill());
    }
}
