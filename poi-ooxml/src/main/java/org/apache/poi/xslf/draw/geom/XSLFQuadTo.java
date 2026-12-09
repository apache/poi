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

import org.apache.poi.sl.draw.geom.AdjustPointIf;
import org.apache.poi.sl.draw.geom.QuadToCommandIf;
import org.apache.poi.util.Beta;
import org.apache.poi.util.Removal;
import org.apache.poi.xddf.usermodel.XDDFPathCommand;
import org.openxmlformats.schemas.drawingml.x2006.main.CTAdjPoint2D;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DQuadBezierTo;

/**
 * Wrapper / delegate for XmlBeans custom geometry
 *
 * @deprecated use {@link XDDFPathCommand} instead
 */
@Beta
@Deprecated
@Removal(version = "8.0.0")
public class XSLFQuadTo extends XDDFPathCommand implements QuadToCommandIf {

    private final CTPath2DQuadBezierTo bezier;

    public XSLFQuadTo(CTPath2DQuadBezierTo bezier) {
        super(Type.QUAD_BEZIER_TO, bezier);
        this.bezier = bezier;
    }

    @Override
    public XSLFAdjustPoint getPt1() {
        return new XSLFAdjustPoint(bezier.getPtArray(0));
    }

    @Override
    public void setPt1(AdjustPointIf pt1) {
        setPoint(0, pt1);
    }

    @Override
    public XSLFAdjustPoint getPt2() {
        return new XSLFAdjustPoint(bezier.getPtArray(1));
    }

    @Override
    public void setPt2(AdjustPointIf pt2) {
        setPoint(1, pt2);
    }

    private void setPoint(int idx, AdjustPointIf pt) {
        for (int i = (idx + 1) - bezier.sizeOfPtArray(); i > 0; i--) {
            bezier.addNewPt();
        }
        CTAdjPoint2D xpt = bezier.getPtArray(idx);
        xpt.setX(pt.getX());
        xpt.setY(pt.getY());
    }
}
