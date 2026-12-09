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

package org.apache.poi.xslf.draw.geom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.apache.poi.sl.draw.geom.CustomGeometry;
import org.apache.poi.sl.draw.geom.PathIf;
import org.apache.poi.sl.usermodel.PaintStyle;
import org.apache.poi.xddf.usermodel.XDDFCustomGeometry2D;
import org.apache.poi.xddf.usermodel.XDDFPath;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.drawingml.x2006.main.CTAdjPoint2D;
import org.openxmlformats.schemas.drawingml.x2006.main.CTCustomGeometry2D;
import org.openxmlformats.schemas.drawingml.x2006.main.CTGeomGuide;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2D;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DArcTo;

class TestXSLFGeometryShims {

    @Test
    void testAdjustPointAndGuide() {
        XSLFAdjustPoint point = new XSLFAdjustPoint(CTAdjPoint2D.Factory.newInstance());
        point.setX("1");
        point.setY("2");
        assertEquals("1", point.getX());
        assertEquals("2", point.getY());

        CTGeomGuide guide = CTGeomGuide.Factory.newInstance();
        guide.setName("adj1");
        guide.setFmla("val 100");
        XSLFGuide shim = new XSLFGuide(guide);
        assertEquals("adj1", shim.getName());
        assertEquals("val 100", shim.getFmla());
        shim.setFmla("val 200");
        assertEquals("val 200", guide.getFmla());

        XSLFAdjustValue value = new XSLFAdjustValue(guide);
        assertEquals("val 200", value.getFormula());
    }

    @Test
    void testArcTo() {
        CTPath2DArcTo arc = CTPath2DArcTo.Factory.newInstance();
        XSLFArcTo shim = new XSLFArcTo(arc);
        shim.setHR("1");
        shim.setWR("2");
        shim.setStAng("3");
        shim.setSwAng("4");
        assertEquals("1", shim.getHR());
        assertEquals("2", shim.getWR());
        assertEquals("3", shim.getStAng());
        assertEquals("4", shim.getSwAng());
    }

    @Test
    void testPath() {
        CTPath2D ctPath = CTPath2D.Factory.newInstance();
        ctPath.addNewMoveTo().addNewPt().setX(1);
        ctPath.addNewLnTo().addNewPt().setX(2);
        XSLFPath path = new XSLFPath(ctPath);

        path.setW(100);
        path.setH(200);
        assertEquals(100, path.getW());
        assertEquals(200, path.getH());

        path.setStroke(false);
        assertFalse(path.isStroked());
        path.setStroke(true);
        assertTrue(path.isStroked());

        path.setFill(PaintStyle.PaintModifier.DARKEN);
        assertEquals(PaintStyle.PaintModifier.DARKEN, path.getFill());
        assertTrue(path.isFilled());
        path.setFill(PaintStyle.PaintModifier.NONE);
        assertFalse(path.isFilled());
        assertEquals(PaintStyle.PaintModifier.NONE, path.getFill());
    }

    @Test
    void testConvertCustomGeometry() {
        CTCustomGeometry2D custGeom = CTCustomGeometry2D.Factory.newInstance();
        XDDFCustomGeometry2D xddf = XDDFCustomGeometry2D.of(custGeom);
        xddf.addAdjustValue().setFormula("val 100");
        xddf.addGuide().setFormula("val 200");
        xddf.addXYAdjustHandle();
        xddf.addPolarAdjustHandle();
        xddf.addConnectionSite();
        XDDFPath xddfPath = xddf.addNewPath();
        xddfPath.addMoveTo();
        xddfPath.addLineTo();

        CustomGeometry cg = XSLFCustomGeometry.convertCustomGeometry(custGeom);
        assertNotNull(cg);
        List<PathIf> paths = new ArrayList<>();
        cg.forEach(paths::add);
        assertEquals(1, paths.size());
    }
}
