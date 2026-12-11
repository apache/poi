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

import java.awt.geom.Path2D;

import org.apache.poi.sl.draw.geom.AdjustPointIf;
import org.apache.poi.sl.draw.geom.ArcToCommandIf;
import org.apache.poi.sl.draw.geom.ClosePathCommand;
import org.apache.poi.sl.draw.geom.Context;
import org.apache.poi.sl.draw.geom.CurveToCommandIf;
import org.apache.poi.sl.draw.geom.LineToCommandIf;
import org.apache.poi.sl.draw.geom.MoveToCommandIf;
import org.apache.poi.sl.draw.geom.PathCommand;
import org.apache.poi.sl.draw.geom.PathIf;
import org.apache.poi.sl.draw.geom.QuadToCommandIf;
import org.apache.poi.sl.usermodel.PaintStyle;
import org.apache.poi.util.Beta;
import org.apache.poi.xddf.usermodel.XDDFPath;
import org.apache.xmlbeans.XmlCursor;
import org.apache.xmlbeans.XmlObject;
import org.openxmlformats.schemas.drawingml.x2006.main.CTAdjPoint2D;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2D;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DArcTo;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DClose;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DCubicBezierTo;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DLineTo;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DMoveTo;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DQuadBezierTo;
import org.openxmlformats.schemas.drawingml.x2006.main.STPathFillMode;

@Beta
public class XDDFPath2D implements PathIf {
    private final XDDFPath path;
    private final CTPath2D pathXml;

    public XDDFPath2D(XDDFPath path) {
        this.path = path;
        this.pathXml = path.getXmlObject();
    }

    @Override
    public void addCommand(PathCommand cmd) {
        // not supported
    }

    @Override
    public Path2D.Double getPath(Context ctx) {
        Path2D.Double path2D = new Path2D.Double();
        try (XmlCursor cur = pathXml.newCursor()) {
            for (boolean hasNext = cur.toFirstChild(); hasNext; hasNext = cur.toNextSibling()) {
                XmlObject xo = cur.getObject();
                PathCommand pc;
                if (xo instanceof CTPath2DArcTo arcTo) {
                    pc = new ArcTo(arcTo);
                } else if (xo instanceof CTPath2DCubicBezierTo cubicBezierTo) {
                    pc = new CurveTo(cubicBezierTo);
                } else if (xo instanceof CTPath2DMoveTo moveTo) {
                    pc = new MoveTo(moveTo);
                } else if (xo instanceof CTPath2DLineTo lineTo) {
                    pc = new LineTo(lineTo);
                } else if (xo instanceof CTPath2DQuadBezierTo quadBezierTo) {
                    pc = new QuadTo(quadBezierTo);
                } else if (xo instanceof CTPath2DClose) {
                    pc = new ClosePathCommand();
                } else {
                    continue;
                }
                pc.execute(path2D, ctx);
            }
        }
        return path2D;
    }

    @Override
    public boolean isStroked() {
        return pathXml.getStroke();
    }

    @Override
    public void setStroke(boolean stroke) {
        pathXml.setStroke(stroke);
    }

    @Override
    public boolean isFilled() {
        return pathXml.getFill() != STPathFillMode.NONE;
    }

    @Override
    public PaintStyle.PaintModifier getFill() {
        return switch (pathXml.getFill().intValue()) {
            case STPathFillMode.INT_NORM -> PaintStyle.PaintModifier.NORM;
            case STPathFillMode.INT_LIGHTEN -> PaintStyle.PaintModifier.LIGHTEN;
            case STPathFillMode.INT_LIGHTEN_LESS -> PaintStyle.PaintModifier.LIGHTEN_LESS;
            case STPathFillMode.INT_DARKEN -> PaintStyle.PaintModifier.DARKEN;
            case STPathFillMode.INT_DARKEN_LESS -> PaintStyle.PaintModifier.DARKEN_LESS;
            default -> PaintStyle.PaintModifier.NONE;
        };
    }

    @Override
    public void setFill(PaintStyle.PaintModifier fill) {
        STPathFillMode.Enum f = switch (fill) {
            case NORM -> STPathFillMode.NORM;
            case LIGHTEN -> STPathFillMode.LIGHTEN;
            case LIGHTEN_LESS -> STPathFillMode.LIGHTEN_LESS;
            case DARKEN -> STPathFillMode.DARKEN;
            case DARKEN_LESS -> STPathFillMode.DARKEN_LESS;
            default -> STPathFillMode.NONE;
        };
        pathXml.setFill(f);
    }

    @Override
    public long getW() {
        return pathXml.getW();
    }

    @Override
    public void setW(long w) {
        pathXml.setW(w);
    }

    @Override
    public long getH() {
        return pathXml.getH();
    }

    @Override
    public void setH(long h) {
        pathXml.setH(h);
    }

    @Override
    public boolean isExtrusionOk() {
        return pathXml.getExtrusionOk();
    }

    @Override
    public void setExtrusionOk(boolean extrusionOk) {
        pathXml.setExtrusionOk(extrusionOk);
    }

    private static final class MoveTo implements MoveToCommandIf {
        private final CTPath2DMoveTo moveTo;

        private MoveTo(CTPath2DMoveTo moveTo) {
            this.moveTo = moveTo;
        }

        @Override
        public AdjustPointIf getPt() {
            return new XDDFAdjustPoint(moveTo.getPt());
        }

        @Override
        public void setPt(AdjustPointIf pt) {
            CTAdjPoint2D xpt = moveTo.getPt();
            if (xpt == null) {
                xpt = moveTo.addNewPt();
            }
            xpt.setX(pt.getX());
            xpt.setY(pt.getY());
        }
    }

    private static final class LineTo implements LineToCommandIf {
        private final CTPath2DLineTo lineTo;

        private LineTo(CTPath2DLineTo lineTo) {
            this.lineTo = lineTo;
        }

        @Override
        public AdjustPointIf getPt() {
            return new XDDFAdjustPoint(lineTo.getPt());
        }

        @Override
        public void setPt(AdjustPointIf pt) {
            CTAdjPoint2D xpt = lineTo.getPt();
            if (xpt == null) {
                xpt = lineTo.addNewPt();
            }
            xpt.setX(pt.getX());
            xpt.setY(pt.getY());
        }
    }

    private static final class QuadTo implements QuadToCommandIf {
        private final CTPath2DQuadBezierTo bezier;

        private QuadTo(CTPath2DQuadBezierTo bezier) {
            this.bezier = bezier;
        }

        @Override
        public AdjustPointIf getPt1() {
            return new XDDFAdjustPoint(bezier.getPtArray(0));
        }

        @Override
        public void setPt1(AdjustPointIf pt1) {
            // not supported
        }

        @Override
        public AdjustPointIf getPt2() {
            return new XDDFAdjustPoint(bezier.getPtArray(1));
        }

        @Override
        public void setPt2(AdjustPointIf pt2) {
            // not supported
        }
    }

    private static final class CurveTo implements CurveToCommandIf {
        private final CTPath2DCubicBezierTo bezier;

        private CurveTo(CTPath2DCubicBezierTo bezier) {
            this.bezier = bezier;
        }

        @Override
        public AdjustPointIf getPt1() {
            return new XDDFAdjustPoint(bezier.getPtArray(0));
        }

        @Override
        public void setPt1(AdjustPointIf pt1) {
            CTAdjPoint2D xpt = getOrCreate(0);
            xpt.setX(pt1.getX());
            xpt.setY(pt1.getY());
        }

        @Override
        public AdjustPointIf getPt2() {
            return new XDDFAdjustPoint(bezier.getPtArray(1));
        }

        @Override
        public void setPt2(AdjustPointIf pt2) {
            CTAdjPoint2D xpt = getOrCreate(1);
            xpt.setX(pt2.getX());
            xpt.setY(pt2.getY());
        }

        @Override
        public AdjustPointIf getPt3() {
            return new XDDFAdjustPoint(bezier.getPtArray(2));
        }

        @Override
        public void setPt3(AdjustPointIf pt3) {
            CTAdjPoint2D xpt = getOrCreate(2);
            xpt.setX(pt3.getX());
            xpt.setY(pt3.getY());
        }

        private CTAdjPoint2D getOrCreate(int idx) {
            for (int i = (idx + 1) - bezier.sizeOfPtArray(); i > 0; i--) {
                bezier.addNewPt();
            }
            return bezier.getPtArray(idx);
        }
    }

    private static final class ArcTo implements ArcToCommandIf {
        private final CTPath2DArcTo arc;

        private ArcTo(CTPath2DArcTo arc) {
            this.arc = arc;
        }

        @Override
        public String getHR() {
            return arc.xgetHR().getStringValue();
        }

        @Override
        public void setHR(String hr) {
            arc.setHR(hr);
        }

        @Override
        public String getWR() {
            return arc.xgetHR().getStringValue();
        }

        @Override
        public void setWR(String wr) {
            arc.setWR(wr);
        }

        @Override
        public String getStAng() {
            return arc.xgetStAng().getStringValue();
        }

        @Override
        public void setStAng(String stAng) {
            arc.setStAng(stAng);
        }

        @Override
        public String getSwAng() {
            return arc.xgetSwAng().getStringValue();
        }

        @Override
        public void setSwAng(String swAng) {
            arc.setSwAng(swAng);
        }
    }
}
