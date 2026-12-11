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

import java.awt.Color;
import java.awt.geom.Rectangle2D;

import org.apache.poi.sl.draw.DrawPaint;
import org.apache.poi.sl.usermodel.PaintStyle.SolidPaint;
import org.apache.poi.sl.usermodel.Shadow;
import org.apache.poi.xddf.usermodel.XDDFOuterShadowEffect;

/**
 * Represents a shadow of a shape. For now supports only outer shadows.
 */
public class XSLFShadow extends XSLFShape implements Shadow<XSLFShape,XSLFTextParagraph> {

    private final XSLFSimpleShape _parent;
    private final XDDFOuterShadowEffect _effect;

    /* package */XSLFShadow(XDDFOuterShadowEffect shape, XSLFSimpleShape parentShape) {
        super(shape.getXmlObject(), parentShape.getSheet());

        _parent = parentShape;
        _effect = shape;
    }

    @Override
    public XSLFSimpleShape getShadowParent() {
        return _parent;
    }

    @Override
    public Rectangle2D getAnchor(){
        return _parent.getAnchor();
    }

    public void setAnchor(Rectangle2D anchor){
        throw new IllegalStateException("You can't set anchor of a shadow");
    }

    /**
     * @return the offset of this shadow in points
     */
    public double getDistance(){
        Double distance = _effect.getDistance();
        return distance == null ? 0 : distance;
    }

    /**
     *
     * @return the direction to offset the shadow in angles
     */
    public double getAngle(){
        Double direction = _effect.getDirection();
        return direction == null ? 0 : direction;
    }

    /**
     *
     * @return the blur radius of the shadow
     * TODO: figure out how to make sense of this property when rendering shadows
     */
    public double getBlur(){
        Double blur = _effect.getBlurRadius();
        return blur == null ? 0 : blur;
    }

    /**
     * @return {@code true} if the shadow offset rotates and flips with its shape, which is the default if unset
     *
     * @since 6.1.0
     */
    @Override
    public boolean isRotateWithShape() {
        return _effect.isRotateWithShape();
    }

    /**
     * @return the color of this shadow.
     * Depending whether the parent shape is filled or stroked, this color is used to fill or stroke this shadow
     */
    public Color getFillColor() {
        SolidPaint ps = getFillStyle();
        if (ps == null) return null;
        return DrawPaint.applyColorTransform(ps.getSolidColor());
    }

    @Override
    public SolidPaint getFillStyle() {
        XSLFTheme theme = getSheet().getTheme();
        if(_effect == null) return null;

        final XSLFColor xc = new XSLFColor(_effect.getXmlObject(), theme, _effect.getSchemeColor(), getSheet());
        return DrawPaint.createSolidPaint(xc.getColorStyle());
    }
}