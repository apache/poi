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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.apache.poi.util.Beta;
import org.apache.poi.util.Internal;
import org.apache.xmlbeans.XmlObject;
import org.openxmlformats.schemas.drawingml.x2006.main.CTAdjPoint2D;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DArcTo;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DCubicBezierTo;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DLineTo;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DMoveTo;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DQuadBezierTo;

@Beta
public class XDDFPathCommand {
    public enum Type {
        MOVE_TO,
        LINE_TO,
        QUAD_BEZIER_TO,
        CUBIC_BEZIER_TO,
        ARC_TO,
        CLOSE
    }

    private final Type type;
    private final XmlObject command;

    @Internal
    protected XDDFPathCommand(Type type, XmlObject command) {
        this.type = type;
        this.command = command;
    }

    public Type getType() {
        return type;
    }

    @Internal
    public XmlObject getXmlObject() {
        return command;
    }

    public List<XDDFAdjustPoint2D> getPoints() {
        final CTAdjPoint2D[] points = switch (type) {
            case MOVE_TO -> new CTAdjPoint2D[]{((CTPath2DMoveTo) command).getPt()};
            case LINE_TO -> new CTAdjPoint2D[]{((CTPath2DLineTo) command).getPt()};
            case QUAD_BEZIER_TO -> ((CTPath2DQuadBezierTo) command).getPtArray();
            case CUBIC_BEZIER_TO -> ((CTPath2DCubicBezierTo) command).getPtArray();
            default -> new CTAdjPoint2D[0];
        };
        List<XDDFAdjustPoint2D> result = new ArrayList<>(points.length);
        for (CTAdjPoint2D point : points) {
            if (point != null) {
                result.add(new XDDFAdjustPoint2D(point));
            }
        }
        return Collections.unmodifiableList(result);
    }

    public XDDFAdjustPoint2D getPoint(int index) {
        return getPoints().get(index);
    }

    public String getHorizontalRadius() {
        return ((CTPath2DArcTo) command).xgetHR().getStringValue();
    }

    public void setHorizontalRadius(String hr) {
        ((CTPath2DArcTo) command).setHR(hr);
    }

    public String getVerticalRadius() {
        return ((CTPath2DArcTo) command).xgetWR().getStringValue();
    }

    public void setVerticalRadius(String wr) {
        ((CTPath2DArcTo) command).setWR(wr);
    }

    public String getStartAngle() {
        return ((CTPath2DArcTo) command).xgetStAng().getStringValue();
    }

    public void setStartAngle(String startAngle) {
        ((CTPath2DArcTo) command).setStAng(startAngle);
    }

    public String getSwingAngle() {
        return ((CTPath2DArcTo) command).xgetSwAng().getStringValue();
    }

    public void setSwingAngle(String swingAngle) {
        ((CTPath2DArcTo) command).setSwAng(swingAngle);
    }
}
