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

package org.apache.poi.xddf.usermodel.geom;

import org.apache.poi.sl.draw.geom.AdjustHandle;
import org.apache.poi.sl.draw.geom.CustomGeometry;
import org.apache.poi.util.Beta;
import org.apache.poi.xddf.usermodel.XDDFAdjustHandlePolar;
import org.apache.poi.xddf.usermodel.XDDFAdjustHandleXY;
import org.apache.poi.xddf.usermodel.XDDFConnectionSite;
import org.apache.poi.xddf.usermodel.XDDFCustomGeometry2D;
import org.apache.poi.xddf.usermodel.XDDFGeometryGuide;
import org.apache.poi.xddf.usermodel.XDDFGeometryRectangle;
import org.apache.poi.xddf.usermodel.XDDFPath;
import org.openxmlformats.schemas.drawingml.x2006.main.CTGeomRect;

@Beta
public final class XDDFGeometryConverter {
    private XDDFGeometryConverter() {
    }

    public static CustomGeometry convert(XDDFCustomGeometry2D custGeom) {
        CustomGeometry cg = new CustomGeometry();
        if (custGeom == null) {
            return cg;
        }

        for (XDDFAdjustHandleXY xy : custGeom.getXYAdjustHandles()) {
            cg.addAdjustHandle(new XYAdjustHandle());
        }
        for (XDDFAdjustHandlePolar pol : custGeom.getPolarAdjustHandles()) {
            cg.addAdjustHandle(new PolarAdjustHandle());
        }

        for (XDDFGeometryGuide gg : custGeom.getAdjustValues()) {
            cg.addAdjustGuide(new XDDFAdjustValue(gg));
        }

        for (XDDFGeometryGuide gg : custGeom.getGuides()) {
            cg.addGeomGuide(new XDDFGuide(gg));
        }

        XDDFGeometryRectangle r = custGeom.getRectangle();
        if (r != null) {
            CTGeomRect rect = r.getXmlObject();
            cg.setTextBounds(
                rect.xgetL().getStringValue(),
                rect.xgetT().getStringValue(),
                rect.xgetR().getStringValue(),
                rect.xgetB().getStringValue());
        }

        for (XDDFConnectionSite cxn : custGeom.getConnectionSites()) {
            cg.addConnectionSite(new org.apache.poi.xddf.usermodel.geom.XDDFConnectionSite(cxn));
        }

        for (XDDFPath p : custGeom.getPaths()) {
            cg.addPath(new XDDFPath2D(p));
        }

        return cg;
    }

    private static final class XYAdjustHandle implements AdjustHandle {
    }

    private static final class PolarAdjustHandle implements AdjustHandle {
    }
}
