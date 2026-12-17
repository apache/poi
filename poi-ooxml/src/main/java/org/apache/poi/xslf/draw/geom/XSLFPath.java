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

import java.awt.geom.Path2D;

import org.apache.poi.sl.draw.geom.ClosePathCommand;
import org.apache.poi.sl.draw.geom.Context;
import org.apache.poi.sl.draw.geom.PathCommand;
import org.apache.poi.sl.draw.geom.PathIf;
import org.apache.poi.sl.usermodel.PaintStyle;
import org.apache.poi.util.Beta;
import org.apache.poi.util.Removal;
import org.apache.poi.xddf.usermodel.PathFillMode;
import org.apache.poi.xddf.usermodel.XDDFPath;
import org.apache.poi.xddf.usermodel.XDDFPathCommand;
import org.apache.xmlbeans.XmlObject;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2D;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DArcTo;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DClose;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DCubicBezierTo;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DLineTo;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DMoveTo;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DQuadBezierTo;

/**
 * Wrapper / delegate for XmlBeans custom geometry
 *
 * @deprecated use {@link XDDFPath} instead
 */
@Beta
@Deprecated
@Removal(version = "8.0.0")
public class XSLFPath implements PathIf {

    private final XDDFPath path;

    public XSLFPath(CTPath2D pathXml) {
        this.path = XDDFPath.of(pathXml);
    }

    @Override
    public void addCommand(PathCommand cmd) {
        // not supported
    }

    @Override
    public Path2D.Double getPath(Context ctx) {
        Path2D.Double path2D = new Path2D.Double();
        for (XDDFPathCommand command : path.getCommands()) {
            PathCommand pc = toPathCommand(command.getXmlObject());
            if (pc != null) {
                pc.execute(path2D, ctx);
            }
        }
        return path2D;
    }

    private static PathCommand toPathCommand(XmlObject xo) {
        if (xo instanceof CTPath2DArcTo arcTo) {
            return new XSLFArcTo(arcTo);
        } else if (xo instanceof CTPath2DCubicBezierTo cubicBezierTo) {
            return new XSLFCurveTo(cubicBezierTo);
        } else if (xo instanceof CTPath2DMoveTo moveTo) {
            return new XSLFMoveTo(moveTo);
        } else if (xo instanceof CTPath2DLineTo lineTo) {
            return new XSLFLineTo(lineTo);
        } else if (xo instanceof CTPath2DQuadBezierTo quadBezierTo) {
            return new XSLFQuadTo(quadBezierTo);
        } else if (xo instanceof CTPath2DClose) {
            return new ClosePathCommand();
        } else {
            return null;
        }
    }

    @Override
    public boolean isStroked() {
        return path.getXmlObject().getStroke();
    }

    @Override
    public void setStroke(boolean stroke) {
        path.getXmlObject().setStroke(stroke);
    }

    @Override
    public boolean isFilled() {
        PathFillMode fill = path.getFill();
        return fill == null || fill != PathFillMode.NONE;
    }

    @Override
    public PaintStyle.PaintModifier getFill() {
        PathFillMode fill = path.getFill();
        if (fill == null) {
            return PaintStyle.PaintModifier.NORM;
        }
        return switch (fill) {
            case NONE -> PaintStyle.PaintModifier.NONE;
            case NORMAL -> PaintStyle.PaintModifier.NORM;
            case LIGHTEN -> PaintStyle.PaintModifier.LIGHTEN;
            case LIGHTEN_LESS -> PaintStyle.PaintModifier.LIGHTEN_LESS;
            case DARKEN -> PaintStyle.PaintModifier.DARKEN;
            case DARKEN_LESS -> PaintStyle.PaintModifier.DARKEN_LESS;
        };
    }

    @Override
    public void setFill(PaintStyle.PaintModifier fill) {
        PathFillMode mode = switch (fill) {
            case NONE -> PathFillMode.NONE;
            case NORM -> PathFillMode.NORMAL;
            case LIGHTEN -> PathFillMode.LIGHTEN;
            case LIGHTEN_LESS -> PathFillMode.LIGHTEN_LESS;
            case DARKEN -> PathFillMode.DARKEN;
            case DARKEN_LESS -> PathFillMode.DARKEN_LESS;
        };
        path.setFill(mode);
    }

    @Override
    public long getW() {
        return path.getWidth();
    }

    @Override
    public void setW(long w) {
        path.setWidth(w);
    }

    @Override
    public long getH() {
        return path.getHeight();
    }

    @Override
    public void setH(long h) {
        path.setHeight(h);
    }

    @Override
    public boolean isExtrusionOk() {
        return path.getXmlObject().getExtrusionOk();
    }

    @Override
    public void setExtrusionOk(boolean extrusionOk) {
        path.getXmlObject().setExtrusionOk(extrusionOk);
    }
}
