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

import org.apache.poi.sl.draw.geom.CustomGeometry;
import org.apache.poi.util.Beta;
import org.apache.poi.util.Removal;
import org.apache.poi.xddf.usermodel.XDDFAdjustHandlePolar;
import org.apache.poi.xddf.usermodel.XDDFAdjustHandleXY;
import org.apache.poi.xddf.usermodel.XDDFConnectionSite;
import org.apache.poi.xddf.usermodel.XDDFCustomGeometry2D;
import org.apache.poi.xddf.usermodel.XDDFGeometryGuide;
import org.apache.poi.xddf.usermodel.XDDFGeometryRectangle;
import org.apache.poi.xddf.usermodel.XDDFPath;
import org.openxmlformats.schemas.drawingml.x2006.main.CTCustomGeometry2D;
import org.openxmlformats.schemas.drawingml.x2006.main.CTGeomRect;

/**
 * Wrapper / delegate for XmlBeans custom geometry
 *
 * @deprecated use {@link XDDFCustomGeometry2D} instead
 */
@Beta
@Deprecated
@Removal(version = "8.0.0")
public class XSLFCustomGeometry extends XDDFCustomGeometry2D {

    private XSLFCustomGeometry(CTCustomGeometry2D custGeom) {
        super(custGeom);
    }

    public static CustomGeometry convertCustomGeometry(CTCustomGeometry2D custGeom) {
        XSLFCustomGeometry geom = new XSLFCustomGeometry(custGeom);
        CustomGeometry cg = new CustomGeometry();

        for (XDDFAdjustHandleXY xy : geom.getXYAdjustHandles()) {
            cg.addAdjustHandle(new XSLFXYAdjustHandle(xy.getXmlObject()));
        }
        for (XDDFAdjustHandlePolar pol : geom.getPolarAdjustHandles()) {
            cg.addAdjustHandle(new XSLFPolarAdjustHandle(pol.getXmlObject()));
        }
        for (XDDFGeometryGuide gg : geom.getAdjustValues()) {
            cg.addAdjustGuide(new XSLFAdjustValue(gg.getXmlObject()));
        }
        for (XDDFGeometryGuide gg : geom.getGuides()) {
            cg.addGeomGuide(new XSLFGuide(gg.getXmlObject()));
        }

        XDDFGeometryRectangle rectangle = geom.getRectangle();
        if (rectangle != null) {
            CTGeomRect r = rectangle.getXmlObject();
            cg.setTextBounds(
                r.xgetL().getStringValue(),
                r.xgetT().getStringValue(),
                r.xgetR().getStringValue(),
                r.xgetB().getStringValue());
        }

        for (XDDFConnectionSite cxn : geom.getConnectionSites()) {
            cg.addConnectionSite(new XSLFConnectionSite(cxn.getXmlObject()));
        }

        for (XDDFPath p : geom.getPaths()) {
            cg.addPath(new XSLFPath(p.getXmlObject()));
        }

        return cg;
    }
}
