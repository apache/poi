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
import java.util.List;

import org.apache.poi.util.Beta;
import org.apache.poi.util.Internal;
import org.apache.xmlbeans.XmlCursor;
import org.apache.xmlbeans.XmlObject;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2D;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DArcTo;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DClose;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DCubicBezierTo;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DLineTo;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DMoveTo;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DQuadBezierTo;

@Beta
public class XDDFPath {
    private final CTPath2D path;

    @Internal
    protected XDDFPath(CTPath2D path) {
        this.path = path;
    }

    /**
     * @since 6.1.0
     */
    @Internal
    public static XDDFPath of(CTPath2D path) {
        return path == null ? null : new XDDFPath(path);
    }

    @Internal
    public CTPath2D getXmlObject() {
        return path;
    }

    /**
     * @since 6.1.0
     */
    public PathFillMode getFill() {
        if (path.isSetFill()) {
            return PathFillMode.valueOf(path.getFill());
        } else {
            return null;
        }
    }

    /**
     * @since 6.1.0
     */
    public void setFill(PathFillMode fill) {
        if (fill == null) {
            if (path.isSetFill()) {
                path.unsetFill();
            }
        } else {
            path.setFill(fill.underlying);
        }
    }

    /**
     * @since 6.1.0
     */
    public long getWidth() {
        return path.getW();
    }

    /**
     * @since 6.1.0
     */
    public void setWidth(long width) {
        path.setW(width);
    }

    /**
     * @since 6.1.0
     */
    public long getHeight() {
        return path.getH();
    }

    /**
     * @since 6.1.0
     */
    public void setHeight(long height) {
        path.setH(height);
    }

    /**
     * @since 6.1.0
     */
    public List<XDDFPathCommand> getCommands() {
        List<XDDFPathCommand> commands = new ArrayList<>();
        try (XmlCursor cursor = path.newCursor()) {
            for (boolean hasNext = cursor.toFirstChild(); hasNext; hasNext = cursor.toNextSibling()) {
                XDDFPathCommand command = toCommand(cursor.getObject());
                if (command != null) {
                    commands.add(command);
                }
            }
        }
        return commands;
    }

    /**
     * @since 6.1.0
     */
    public int countCommands() {
        return getCommands().size();
    }

    /**
     * @since 6.1.0
     */
    public XDDFPathCommand getCommand(int index) {
        return getCommands().get(index);
    }

    /**
     * @since 6.1.0
     */
    public XDDFPathCommand addMoveTo() {
        CTPath2DMoveTo moveTo = path.addNewMoveTo();
        if (moveTo.getPt() == null) {
            moveTo.addNewPt();
        }
        return new XDDFPathCommand(XDDFPathCommand.Type.MOVE_TO, moveTo);
    }

    /**
     * @since 6.1.0
     */
    public XDDFPathCommand addLineTo() {
        CTPath2DLineTo lineTo = path.addNewLnTo();
        if (lineTo.getPt() == null) {
            lineTo.addNewPt();
        }
        return new XDDFPathCommand(XDDFPathCommand.Type.LINE_TO, lineTo);
    }

    /**
     * @since 6.1.0
     */
    public XDDFPathCommand addQuadBezierTo() {
        CTPath2DQuadBezierTo bezier = path.addNewQuadBezTo();
        while (bezier.sizeOfPtArray() < 2) {
            bezier.addNewPt();
        }
        return new XDDFPathCommand(XDDFPathCommand.Type.QUAD_BEZIER_TO, bezier);
    }

    /**
     * @since 6.1.0
     */
    public XDDFPathCommand addCubicBezierTo() {
        CTPath2DCubicBezierTo bezier = path.addNewCubicBezTo();
        while (bezier.sizeOfPtArray() < 3) {
            bezier.addNewPt();
        }
        return new XDDFPathCommand(XDDFPathCommand.Type.CUBIC_BEZIER_TO, bezier);
    }

    /**
     * @since 6.1.0
     */
    public XDDFPathCommand addArcTo() {
        return new XDDFPathCommand(XDDFPathCommand.Type.ARC_TO, path.addNewArcTo());
    }

    /**
     * @since 6.1.0
     */
    public XDDFPathCommand addClosePath() {
        return new XDDFPathCommand(XDDFPathCommand.Type.CLOSE, path.addNewClose());
    }

    /**
     * @since 6.1.0
     */
    public void removeCommand(int index) {
        List<XDDFPathCommand> commands = getCommands();
        XDDFPathCommand command = commands.get(index);
        int occurrence = 0;
        for (int i = 0; i < index; i++) {
            if (commands.get(i).getType() == command.getType()) {
                occurrence++;
            }
        }
        switch (command.getType()) {
            case MOVE_TO -> path.removeMoveTo(occurrence);
            case LINE_TO -> path.removeLnTo(occurrence);
            case QUAD_BEZIER_TO -> path.removeQuadBezTo(occurrence);
            case CUBIC_BEZIER_TO -> path.removeCubicBezTo(occurrence);
            case ARC_TO -> path.removeArcTo(occurrence);
            case CLOSE -> path.removeClose(occurrence);
        }
    }

    private static XDDFPathCommand toCommand(XmlObject object) {
        if (object instanceof CTPath2DMoveTo) {
            return new XDDFPathCommand(XDDFPathCommand.Type.MOVE_TO, object);
        } else if (object instanceof CTPath2DLineTo) {
            return new XDDFPathCommand(XDDFPathCommand.Type.LINE_TO, object);
        } else if (object instanceof CTPath2DQuadBezierTo) {
            return new XDDFPathCommand(XDDFPathCommand.Type.QUAD_BEZIER_TO, object);
        } else if (object instanceof CTPath2DCubicBezierTo) {
            return new XDDFPathCommand(XDDFPathCommand.Type.CUBIC_BEZIER_TO, object);
        } else if (object instanceof CTPath2DArcTo) {
            return new XDDFPathCommand(XDDFPathCommand.Type.ARC_TO, object);
        } else if (object instanceof CTPath2DClose) {
            return new XDDFPathCommand(XDDFPathCommand.Type.CLOSE, object);
        } else {
            return null;
        }
    }
}
