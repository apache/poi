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

package org.apache.poi.xssf.usermodel;

import org.apache.poi.xddf.usermodel.FontCollectionIndex;
import org.apache.poi.xddf.usermodel.PresetGeometry;
import org.apache.poi.xddf.usermodel.SchemeColor;
import org.apache.poi.xddf.usermodel.XDDFColor;
import org.apache.poi.xddf.usermodel.XDDFFontReference;
import org.apache.poi.xddf.usermodel.XDDFPoint2D;
import org.apache.poi.xddf.usermodel.XDDFPositiveSize2D;
import org.apache.poi.xddf.usermodel.XDDFShapeProperties;
import org.apache.poi.xddf.usermodel.XDDFShapeStyle;
import org.apache.poi.xddf.usermodel.XDDFStyleMatrixReference;
import org.openxmlformats.schemas.drawingml.x2006.main.CTShapeProperties;
import org.openxmlformats.schemas.drawingml.x2006.spreadsheetDrawing.CTConnector;
import org.openxmlformats.schemas.drawingml.x2006.spreadsheetDrawing.CTConnectorNonVisual;
import org.apache.poi.util.Internal;

/**
 * A connection shape drawing element. A connection shape is a line, etc.
 * that connects two other shapes in this drawing.
 */
public final class XSSFConnector extends XSSFShape {

    private static CTConnector prototype;

    private final CTConnector ctShape;

    /**
     * Construct a new XSSFConnector object.
     *
     * @param drawing the XSSFDrawing that owns this shape
     * @param ctShape the shape bean that holds all the shape properties
     */
    protected XSSFConnector(XSSFDrawing drawing, CTConnector ctShape) {
        this.drawing = drawing;
        this.ctShape = ctShape;
    }

    /**
     * Initialize default structure of a new auto-shape
     *
     */
    protected static CTConnector prototype() {
        if(prototype == null) {
            CTConnector shape = CTConnector.Factory.newInstance();
            CTConnectorNonVisual nv = shape.addNewNvCxnSpPr();
            var nvp = nv.addNewCNvPr();
            nvp.setId(1);
            nvp.setName("Shape 1");
            nv.addNewCNvCxnSpPr();

            var spPr = shape.addNewSpPr();
            var props = new XDDFShapeProperties(spPr);
            var t2d = props.getOrCreateTransform2D();
            t2d.setExtension(new XDDFPositiveSize2D(0, 0));
            t2d.setOffset(new XDDFPoint2D(0, 0));
            props.getOrCreatePresetGeometry2D().setGeometry(PresetGeometry.LINE);
            spPr.getPrstGeom().addNewAvLst();

            XDDFShapeStyle style = XDDFShapeStyle.of(shape.addNewStyle());
            XDDFStyleMatrixReference lnRef = style.getOrCreateLineReference();
            lnRef.setIndex(1);
            lnRef.setColor(XDDFColor.from(SchemeColor.ACCENT_1));

            XDDFStyleMatrixReference fillRef = style.getOrCreateFillReference();
            fillRef.setIndex(0);
            fillRef.setColor(XDDFColor.from(SchemeColor.ACCENT_1));

            XDDFStyleMatrixReference effectRef = style.getOrCreateEffectReference();
            effectRef.setIndex(0);
            effectRef.setColor(XDDFColor.from(SchemeColor.ACCENT_1));

            XDDFFontReference fontRef = style.getOrCreateFontReference();
            fontRef.setIndex(FontCollectionIndex.MINOR);
            fontRef.setColor(XDDFColor.from(SchemeColor.TEXT_1));

            prototype = shape;
        }
        return prototype;
    }

    @Internal
    public CTConnector getCTConnector(){
        return ctShape;
    }

    /**
     * Gets the shape type, one of the constants defined in {@link org.apache.poi.ss.usermodel.ShapeTypes}.
     *
     * @return the shape type
     * @see org.apache.poi.ss.usermodel.ShapeTypes
     */
    public int getShapeType() {
        return getDrawingShapeProperties().getPresetGeometry2D().getGeometry().getOoxmlId();
    }

    /**
     * Sets the shape types.
     *
     * @param type the shape type, one of the constants defined in {@link org.apache.poi.ss.usermodel.ShapeTypes}.
     * @see org.apache.poi.ss.usermodel.ShapeTypes
     */
    public void setShapeType(int type) {
        PresetGeometry preset = PresetGeometry.fromOoxmlId(type);
        if (preset != null) {
            getDrawingShapeProperties().getOrCreatePresetGeometry2D().setGeometry(preset);
        }
    }

    @Override
    protected CTShapeProperties getShapeProperties(){
        return ctShape.getSpPr();
    }

    @Override
    public String getShapeName() {
        return ctShape.getNvCxnSpPr().getCNvPr().getName();
    }
}
