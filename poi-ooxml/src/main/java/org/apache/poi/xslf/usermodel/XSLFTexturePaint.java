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

package org.apache.poi.xslf.usermodel;

import java.awt.geom.Dimension2D;
import java.awt.geom.Point2D;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import org.apache.poi.ooxml.POIXMLDocumentPart;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackageRelationship;
import org.apache.poi.sl.usermodel.ColorStyle;
import org.apache.poi.sl.usermodel.Insets2D;
import org.apache.poi.sl.usermodel.PaintStyle;
import org.apache.poi.sl.usermodel.Shape;
import org.apache.poi.util.Dimension2DDouble;
import org.apache.poi.util.Internal;
import org.apache.poi.util.Units;
import org.apache.poi.xddf.usermodel.RectangleAlignment;
import org.apache.poi.xddf.usermodel.TileFlipMode;
import org.apache.poi.xddf.usermodel.XDDFColor;
import org.apache.poi.xddf.usermodel.XDDFColorSchemeBased;
import org.apache.poi.xddf.usermodel.XDDFDuotoneEffect;
import org.apache.poi.xddf.usermodel.XDDFPicture;
import org.apache.poi.xddf.usermodel.XDDFPictureFillProperties;
import org.apache.poi.xddf.usermodel.XDDFRelativeRectangle;
import org.apache.poi.xddf.usermodel.XDDFTileInfoProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTSchemeColor;

@Internal
public class XSLFTexturePaint implements PaintStyle.TexturePaint {
    private final XSLFShape shape;
    private final XDDFPictureFillProperties blipFill;
    private final PackagePart parentPart;
    private final XDDFPicture blip;
    private final CTSchemeColor phClr;
    private final XSLFTheme theme;
    private final XSLFSheet sheet;

    /**
     * @since 6.1.0
     */
    public XSLFTexturePaint(final XSLFShape shape, final XDDFPictureFillProperties blipFill, final PackagePart parentPart, CTSchemeColor phClr, final XSLFTheme theme, final XSLFSheet sheet) {
        this.shape = shape;
        this.blipFill = blipFill;
        this.parentPart = parentPart;
        blip = blipFill.getPicture();
        this.phClr = phClr;
        this.theme = theme;
        this.sheet = sheet;
    }


    private PackagePart getPart() throws InvalidFormatException {
        String blipId = blip.getEmbedId();
        if (shape.getParent() != null && shape.getParent() instanceof XSLFDiagram.XSLFDiagramGroupShape) {
            XSLFDiagram.XSLFDiagramGroupShape diagramGroupShape = (XSLFDiagram.XSLFDiagramGroupShape) shape.getParent();
            POIXMLDocumentPart documentPart = diagramGroupShape.getRelationById(blipId);
            if (documentPart != null) {
                return documentPart.getPackagePart();
            }
        }
        PackageRelationship rel = parentPart.getRelationship(blipId);
        return parentPart.getRelatedPart(rel);
    }

    @Override
    public InputStream getImageData() {
        try {
            return getPart().getInputStream();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to read image data", e);
        }
    }

    @Override
    public String getContentType() {
        if (blip == null || blip.getEmbedId() == null || blip.getEmbedId().isEmpty()) {
            return null;
        }
        //TODO map content-type
        try {
            return getPart().getContentType();
        } catch (InvalidFormatException e) {
            throw new IllegalStateException("Failed to read package part", e);
        }
    }

    @Override
    public int getAlpha() {
        Integer alpha = blip.getAlpha();
        return alpha == null ? 100000 : alpha;
    }

    @Override
    public boolean isRotatedWithShape() {
        Boolean rotating = blipFill.isRotatingWithShape();
        return rotating == null || rotating;
    }

    @Override
    public Dimension2D getScale() {
        XDDFTileInfoProperties tile = blipFill.getTileInfoProperties();
        return (tile == null) ? null : new Dimension2DDouble(
                tile.getSx() == null ? 1 : tile.getSx()/100_000.,
                tile.getSy() == null ? 1 : tile.getSy()/100_000.);
    }

    @Override
    public Point2D getOffset() {
        XDDFTileInfoProperties tile = blipFill.getTileInfoProperties();
        return (tile == null) ? null : new Point2D.Double(
                tile.getTx() == null ? 0 : Units.toPoints(tile.getTx()),
                tile.getTy() == null ? 0 : Units.toPoints(tile.getTy()));
    }

    @Override
    public PaintStyle.FlipMode getFlipMode() {
        XDDFTileInfoProperties tile = blipFill.getTileInfoProperties();
        TileFlipMode flip = tile == null || tile.getFlipMode() == null ? TileFlipMode.NONE : tile.getFlipMode();
        return switch (flip) {
            case X -> FlipMode.X;
            case Y -> FlipMode.Y;
            case XY -> FlipMode.XY;
            default -> FlipMode.NONE;
        };
    }

    @Override
    public PaintStyle.TextureAlignment getAlignment() {
        XDDFTileInfoProperties tile = blipFill.getTileInfoProperties();
        RectangleAlignment alignment = tile == null ? null : tile.getAlignment();
        return alignment == null ? null : PaintStyle.TextureAlignment.fromOoxmlId(alignment.getOoxmlName());
    }

    @Override
    public Insets2D getInsets() {
        return getRectVal(blipFill.getSourceRectangle());
    }

    @Override
    public Insets2D getStretch() {
        return getRectVal(blipFill.getStetchInfoProperties() == null
                ? null : blipFill.getStetchInfoProperties().getFillRectangle());
    }

    @Override
    public List<ColorStyle> getDuoTone() {
        List<XDDFDuotoneEffect> duoEffects = blip.getDuotoneEffects();
        if (duoEffects.isEmpty()) {
            return null;
        }
        List<ColorStyle> colors = new ArrayList<>();
        for (XDDFColor color : duoEffects.get(0).getColors()) {
            if (color instanceof XDDFColorSchemeBased scheme) {
                colors.add(new XSLFColor(scheme.getSchemeColor(), theme, phClr, sheet).getColorStyle());
            }
        }
        return colors;
    }

    @Override
    public Shape getShape() {
        return shape;
    }

    private static Insets2D getRectVal(XDDFRelativeRectangle rect) {
        return rect == null ? null : new Insets2D(
            getRectVal(rect.getTop()),
            getRectVal(rect.getLeft()),
            getRectVal(rect.getBottom()),
            getRectVal(rect.getRight())
        );
    }

    private static int getRectVal(Integer val) {
        return val == null ? 0 : val;
    }
}
