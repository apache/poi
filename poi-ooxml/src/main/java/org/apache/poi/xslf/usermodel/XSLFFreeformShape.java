/*
 *  ====================================================================
 *    Licensed to the Apache Software Foundation (ASF) under one or more
 *    contributor license agreements.  See the NOTICE file distributed with
 *    this work for additional information regarding copyright ownership.
 *    The ASF licenses this file to You under the Apache License, Version 2.0
 *    (the "License"); you may not use this file except in compliance with
 *    the License.  You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *    Unless required by applicable law or agreed to in writing, software
 *    distributed under the License is distributed on an "AS IS" BASIS,
 *    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *    See the License for the specific language governing permissions and
 *    limitations under the License.
 * ====================================================================
 */

package org.apache.poi.xslf.usermodel;

import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.util.List;

import org.apache.logging.log4j.Logger;
import org.apache.poi.logging.PoiLogManager;
import org.apache.poi.sl.draw.geom.CustomGeometry;
import org.apache.poi.sl.usermodel.FreeformShape;
import org.apache.poi.util.Beta;
import org.apache.poi.util.Units;
import org.apache.poi.xddf.usermodel.XDDFAdjustPoint2D;
import org.apache.poi.xddf.usermodel.XDDFCustomGeometry2D;
import org.apache.poi.xddf.usermodel.XDDFPath;
import org.apache.poi.xddf.usermodel.XDDFPathCommand;
import org.apache.poi.xddf.usermodel.XDDFShapeProperties;
import org.apache.poi.xddf.usermodel.geom.XDDFGeometryConverter;
import org.apache.xmlbeans.XmlObject;
import org.openxmlformats.schemas.drawingml.x2006.main.CTCustomGeometry2D;
import org.openxmlformats.schemas.drawingml.x2006.main.CTGeomRect;
import org.openxmlformats.schemas.drawingml.x2006.main.CTShapeProperties;
import org.openxmlformats.schemas.presentationml.x2006.main.CTShape;
import org.openxmlformats.schemas.presentationml.x2006.main.CTShapeNonVisual;

/**
 * Represents a custom geometric shape.
 * This shape will consist of a series of lines and curves described within a creation path.
 */
@Beta
public class XSLFFreeformShape extends XSLFAutoShape
    implements FreeformShape<XSLFShape,XSLFTextParagraph> {

    private static final Logger LOG = PoiLogManager.getLogger(XSLFFreeformShape.class);

    /*package*/ XSLFFreeformShape(CTShape shape, XSLFSheet sheet) {
        super(shape, sheet);
    }

    @Override
    public int setPath(final Path2D path) {
        final XDDFShapeProperties props = getXDDFShapeProperties();
        if (props == null) {
            return -1;
        }

        final Rectangle2D bounds = path.getBounds2D();
        final int x0 = Units.toEMU(bounds.getX());
        final int y0 = Units.toEMU(bounds.getY());
        final PathIterator it = path.getPathIterator(new AffineTransform());
        int numPoints = 0;

        final XDDFCustomGeometry2D geom = props.getOrCreateCustomGeometry2D();
        for (int i = geom.getPaths().size() - 1; i >= 0; i--) {
            geom.removePath(i);
        }
        final XDDFPath xddfPath = geom.addNewPath();
        xddfPath.setHeight(Units.toEMU(bounds.getHeight()));
        xddfPath.setWidth(Units.toEMU(bounds.getWidth()));

        final double[] vals = new double[6];
        while (!it.isDone()) {
            final int type = it.currentSegment(vals);
            final List<XDDFAdjustPoint2D> points = switch (type) {
                case PathIterator.SEG_MOVETO -> xddfPath.addMoveTo().getPoints();
                case PathIterator.SEG_LINETO -> xddfPath.addLineTo().getPoints();
                case PathIterator.SEG_QUADTO -> xddfPath.addQuadBezierTo().getPoints();
                case PathIterator.SEG_CUBICTO -> xddfPath.addCubicBezierTo().getPoints();
                case PathIterator.SEG_CLOSE -> {
                    xddfPath.addClosePath();
                    yield List.of();
                }
                default -> throw new IllegalStateException("Unrecognized path segment type: " + type);
            };

            int i=0;
            for (final XDDFAdjustPoint2D point : points) {
                point.setX(Units.toEMU(vals[i++])-x0);
                point.setY(Units.toEMU(vals[i++])-y0);
            }

            numPoints += Math.max(points.size(), 1);
            it.next();
        }

        setAnchor(bounds);
        return numPoints;
    }

    /**
     * @return definition of the shape geometry
     */
    @Override
    public CustomGeometry getGeometry() {
        final XmlObject xo = getShapeProperties();
        if (!(xo instanceof CTShapeProperties spr)) {
            return null;
        }

        return XDDFGeometryConverter.convert(XDDFCustomGeometry2D.of(spr.getCustGeom()));
    }

    @Override
    public Path2D.Double getPath() {
        final Path2D.Double path = new Path2D.Double();

        final XmlObject xo = getShapeProperties();
        if (!(xo instanceof CTShapeProperties spr)) {
            return null;
        }

        final XDDFCustomGeometry2D geom = XDDFCustomGeometry2D.of(spr.getCustGeom());
        if (geom != null) {
            for (XDDFPath spPath : geom.getPaths()) {
                for (XDDFPathCommand command : spPath.getCommands()) {
                    switch (command.getType()) {
                        case MOVE_TO -> path.moveTo(
                            Double.parseDouble(command.getPoint(0).getX()),
                            Double.parseDouble(command.getPoint(0).getY()));
                        case LINE_TO -> path.lineTo(
                            Double.parseDouble(command.getPoint(0).getX()),
                            Double.parseDouble(command.getPoint(0).getY()));
                        case QUAD_BEZIER_TO -> path.quadTo(
                            Double.parseDouble(command.getPoint(0).getX()),
                            Double.parseDouble(command.getPoint(0).getY()),
                            Double.parseDouble(command.getPoint(1).getX()),
                            Double.parseDouble(command.getPoint(1).getY()));
                        case CUBIC_BEZIER_TO -> path.curveTo(
                            Double.parseDouble(command.getPoint(0).getX()),
                            Double.parseDouble(command.getPoint(0).getY()),
                            Double.parseDouble(command.getPoint(1).getX()),
                            Double.parseDouble(command.getPoint(1).getY()),
                            Double.parseDouble(command.getPoint(2).getX()),
                            Double.parseDouble(command.getPoint(2).getY()));
                        case CLOSE -> path.closePath();
                        default -> LOG.atWarn().log("can't handle path of type {}", command.getType());
                    }
                }
            }
        }

        // the created path starts at (x=0, y=0).
        // this used to scale each path element to the path bounding box,
        // but now the dimensions/relations are kept as-is
        final AffineTransform at = new AffineTransform();

        final var xfrm = getXDDFXfrm(false);
        final Rectangle2D xfrm2d = new Rectangle2D.Double
                (xfrm.getOffset().getX(), xfrm.getOffset().getY(), xfrm.getExtension().getX(), xfrm.getExtension().getY());

        final Rectangle2D bounds = getAnchor();
        at.translate(bounds.getX()+bounds.getCenterX(), bounds.getY()+bounds.getCenterY());
        at.scale(1./Units.EMU_PER_POINT, 1./Units.EMU_PER_POINT);
        at.translate(-xfrm2d.getCenterX(), -xfrm2d.getCenterY());
        return new Path2D.Double(at.createTransformedShape(path));
    }

    /**
     * @param shapeId 1-based shapeId
     */
    static CTShape prototype(int shapeId) {
        CTShape ct = CTShape.Factory.newInstance();
        CTShapeNonVisual nvSpPr = ct.addNewNvSpPr();
        var cnv = nvSpPr.addNewCNvPr();
        cnv.setName("Freeform " + shapeId);
        cnv.setId(shapeId);
        nvSpPr.addNewCNvSpPr();
        nvSpPr.addNewNvPr();
        CTShapeProperties spPr = ct.addNewSpPr();
        CTCustomGeometry2D geom = spPr.addNewCustGeom();
        geom.addNewAvLst();
        geom.addNewGdLst();
        geom.addNewAhLst();
        geom.addNewCxnLst();
        CTGeomRect rect = geom.addNewRect();
        rect.setR("r");
        rect.setB("b");
        rect.setT("t");
        rect.setL("l");
        geom.addNewPathLst();
        return ct;
    }
}
