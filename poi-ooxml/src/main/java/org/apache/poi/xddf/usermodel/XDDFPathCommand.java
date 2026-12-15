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
import org.openxmlformats.schemas.drawingml.x2006.main.STAdjAngle;
import org.openxmlformats.schemas.drawingml.x2006.main.STAdjCoordinate;

/**
 * A command of a custom geometry path.
 *
 * @since 6.1.0
 */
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

    /**
     * Returns the arcTo command, if this command is an arcTo.
     *
     * @return the arcTo xml object
     * @throws IllegalStateException if this command is not an arcTo
     */
    private CTPath2DArcTo getArcTo() {
        if (type != Type.ARC_TO) {
            throw new IllegalStateException("Command is not an arcTo, but: " + type);
        }
        return (CTPath2DArcTo) command;
    }

    public String getHorizontalRadius() {
        STAdjCoordinate hr = getArcTo().xgetHR();
        return hr == null ? null : hr.getStringValue();
    }

    public void setHorizontalRadius(String hr) {
        getArcTo().setHR(hr);
    }

    public String getVerticalRadius() {
        STAdjCoordinate wr = getArcTo().xgetWR();
        return wr == null ? null : wr.getStringValue();
    }

    public void setVerticalRadius(String wr) {
        getArcTo().setWR(wr);
    }

    public String getStartAngle() {
        STAdjAngle stAng = getArcTo().xgetStAng();
        return stAng == null ? null : stAng.getStringValue();
    }

    public void setStartAngle(String startAngle) {
        getArcTo().setStAng(startAngle);
    }

    public String getSwingAngle() {
        STAdjAngle swAng = getArcTo().xgetSwAng();
        return swAng == null ? null : swAng.getStringValue();
    }

    public void setSwingAngle(String swingAngle) {
        getArcTo().setSwAng(swingAngle);
    }
}
