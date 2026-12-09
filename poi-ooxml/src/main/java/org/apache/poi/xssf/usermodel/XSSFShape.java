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

import org.apache.poi.ss.usermodel.Shape;
import org.apache.poi.util.MathUtil;
import org.apache.poi.util.Units;
import org.apache.poi.xddf.usermodel.PresetLineDash;
import org.apache.poi.xddf.usermodel.XDDFColor;
import org.apache.poi.xddf.usermodel.XDDFLineProperties;
import org.apache.poi.xddf.usermodel.XDDFNoFillProperties;
import org.apache.poi.xddf.usermodel.XDDFPresetLineDash;
import org.apache.poi.xddf.usermodel.XDDFShapeProperties;
import org.apache.poi.xddf.usermodel.XDDFSolidFillProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTShapeProperties;

/**
 * Represents a shape in a SpreadsheetML drawing.
 */
public abstract class XSSFShape implements Shape {

    /**
     * Parent drawing
     */
    protected XSSFDrawing drawing;

    /**
     * The parent shape, always not-null for shapes in groups
     */
    protected XSSFShapeGroup parent;

    /**
     * anchor that is used by this shape
     */
    protected XSSFAnchor anchor;

    /**
     * Return the drawing that owns this shape
     *
     * @return the parent drawing that owns this shape
     */
    public XSSFDrawing getDrawing(){
        return drawing;
    }

    @Override
    public XSSFShapeGroup getParent()
    {
        return parent;
    }

    /**
     * @return  the anchor that is used by this shape.
     */
    @Override
    public XSSFAnchor getAnchor()
    {
        return anchor;
    }

    /**
     * Returns xml bean with shape properties.
     *
     * @return xml bean with shape properties.
     */
    protected abstract CTShapeProperties getShapeProperties();

    /**
     * @return the shape properties as XDDF holder, or null if none are defined
     */
    protected XDDFShapeProperties getDrawingShapeProperties() {
        CTShapeProperties props = getShapeProperties();
        return props == null ? null : new XDDFShapeProperties(props);
    }

    @Override
    public boolean isNoFill() {
        XDDFShapeProperties props = getDrawingShapeProperties();
        return props != null && props.getFillProperties() instanceof XDDFNoFillProperties;
    }

    @Override
    public void setNoFill(boolean noFill) {
        XDDFShapeProperties props = getDrawingShapeProperties();
        if (props != null) {
            //unset solid and pattern fills if they are set
            props.setFillProperties(new XDDFNoFillProperties());
        }
    }

    @Override
    public void setFillColor(int red, int green, int blue) {
        XDDFShapeProperties props = getDrawingShapeProperties();
        if (props != null) {
            props.setFillProperties(new XDDFSolidFillProperties(
                XDDFColor.from(new byte[]{(byte) red, (byte) green, (byte) blue})));
        }
    }

    @Override
    public void setLineStyleColor( int red, int green, int blue ) {
        XDDFShapeProperties props = getDrawingShapeProperties();
        if (props != null) {
            XDDFLineProperties ln = props.getOrCreateLineProperties();
            ln.setFillProperties(new XDDFSolidFillProperties(
                XDDFColor.from(new byte[]{(byte) red, (byte) green, (byte) blue})));
        }
    }

    /**
     * Specifies the width to be used for the underline stroke.
     *
     * @param lineWidth width in points
     */
    public void setLineWidth( double lineWidth ) {
        XDDFShapeProperties props = getDrawingShapeProperties();
        if (props != null) {
            XDDFLineProperties ln = props.getOrCreateLineProperties();
            ln.setWidth((double) MathUtil.safeDoubleToInt(lineWidth * Units.EMU_PER_POINT));
        }
    }

    /**
     * Sets the line style.
     */
    public void setLineStyle( int lineStyle ) {
        XDDFShapeProperties props = getDrawingShapeProperties();
        if (props != null) {
            PresetLineDash dash = PresetLineDash.fromOoxmlId(lineStyle + 1);
            if (dash != null) {
                XDDFLineProperties ln = props.getOrCreateLineProperties();
                ln.setPresetDash(new XDDFPresetLineDash(dash));
            }
        }
    }

}
