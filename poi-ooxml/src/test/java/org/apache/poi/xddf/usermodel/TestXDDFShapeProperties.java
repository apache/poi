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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.drawingml.x2006.main.CTCustomGeometry2D;
import org.openxmlformats.schemas.drawingml.x2006.main.CTEffectContainer;
import org.openxmlformats.schemas.drawingml.x2006.main.CTEffectList;
import org.openxmlformats.schemas.drawingml.x2006.main.CTGroupShapeProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPresetGeometry2D;
import org.openxmlformats.schemas.drawingml.x2006.main.CTShapeProperties;

class TestXDDFShapeProperties {
    @Test
    void testShapePropertiesGetOrCreate() {
        XDDFShapeProperties props = new XDDFShapeProperties(CTShapeProperties.Factory.newInstance());
        assertNull(props.getTransform2D());
        assertNull(props.getPresetGeometry2D());
        assertNull(props.getCustomGeometry2D());

        XDDFTransform2D transform = props.getOrCreateTransform2D();
        assertNotNull(transform);
        assertSame(transform.getXmlObject(), props.getOrCreateTransform2D().getXmlObject());

        transform.setOffset(new XDDFPoint2D(12700, 25400));
        transform.setExtension(new XDDFPositiveSize2D(100000, 200000));
        transform.setRotation(45.0);
        transform.setFlipHorizontal(true);

        assertEquals(12700, props.getTransform2D().getOffset().getX());
        assertEquals(25400, props.getTransform2D().getOffset().getY());
        assertEquals(100000, props.getTransform2D().getExtension().getX());
        assertEquals(200000, props.getTransform2D().getExtension().getY());
        assertEquals(45.0, props.getTransform2D().getRotation(), 0.001);
        assertEquals(Boolean.TRUE, props.getTransform2D().getFlipHorizontal());

        XDDFPresetGeometry2D preset = props.getOrCreatePresetGeometry2D();
        preset.setGeometry(PresetGeometry.RECTANGLE);
        assertSame(preset.getXmlObject(), props.getOrCreatePresetGeometry2D().getXmlObject());
        assertEquals(PresetGeometry.RECTANGLE, props.getPresetGeometry2D().getGeometry());

        assertNotNull(props.getOrCreateCustomGeometry2D());
        assertNotNull(props.getOrCreateLineProperties());
        assertNotNull(props.getOrCreateEffectList());
    }

    @Test
    void testGeometryChoiceIsExclusive() {
        XDDFShapeProperties props = new XDDFShapeProperties(CTShapeProperties.Factory.newInstance());

        props.getOrCreatePresetGeometry2D().setGeometry(PresetGeometry.RECTANGLE);
        assertNotNull(props.getPresetGeometry2D());
        props.getOrCreateCustomGeometry2D();
        assertNull(props.getPresetGeometry2D());
        assertNotNull(props.getCustomGeometry2D());

        props.getOrCreatePresetGeometry2D();
        assertNull(props.getCustomGeometry2D());
        assertNotNull(props.getPresetGeometry2D());

        props.getOrCreateCustomGeometry2D();
        props.setPresetGeometry2D(XDDFPresetGeometry2D.of(CTPresetGeometry2D.Factory.newInstance()));
        assertNull(props.getCustomGeometry2D());
        props.setCustomGeometry2D(XDDFCustomGeometry2D.of(CTCustomGeometry2D.Factory.newInstance()));
        assertNull(props.getPresetGeometry2D());
        assertNotNull(props.getCustomGeometry2D());

        // setting null only removes the given geometry
        props.setPresetGeometry2D(null);
        assertNotNull(props.getCustomGeometry2D());
        props.setCustomGeometry2D(null);
        assertNull(props.getCustomGeometry2D());
    }

    @Test
    void testSetFillPropertiesWithCurrentObject() {
        XDDFShapeProperties props = new XDDFShapeProperties(CTShapeProperties.Factory.newInstance());
        props.setFillProperties(new XDDFSolidFillProperties(XDDFColor.from(PresetColor.RED)));

        // resetting with the currently attached object must not throw
        props.setFillProperties(props.getFillProperties());

        assertTrue(props.getFillProperties() instanceof XDDFSolidFillProperties);
    }

    @Test
    void testEffectChoiceIsExclusive() {
        XDDFShapeProperties props = new XDDFShapeProperties(CTShapeProperties.Factory.newInstance());

        props.getOrCreateEffectList();
        assertNotNull(props.getEffectList());
        props.getOrCreateEffectContainer();
        assertNull(props.getEffectList());
        assertNotNull(props.getEffectContainer());
        props.getOrCreateEffectList();
        assertNull(props.getEffectContainer());
        assertNotNull(props.getEffectList());

        props.setEffectContainer(new XDDFEffectContainer(CTEffectContainer.Factory.newInstance()));
        assertNull(props.getEffectList());
        props.setEffectList(new XDDFEffectList(CTEffectList.Factory.newInstance()));
        assertNull(props.getEffectContainer());

        // resetting with the currently attached object must not throw
        props.setEffectList(props.getEffectList());
        props.setEffectContainer(props.getEffectContainer());

        props.setEffectList(null);
        assertNull(props.getEffectList());
        props.setEffectContainer(null);
        assertNull(props.getEffectContainer());
    }

    @Test
    void testArcCommandAccessors() {
        XDDFShapeProperties props = new XDDFShapeProperties(CTShapeProperties.Factory.newInstance());
        XDDFPath path = props.getOrCreateCustomGeometry2D().addNewPath();

        XDDFPathCommand arc = path.addArcTo();
        assertDoesNotThrow(arc::getHorizontalRadius);
        arc.setHorizontalRadius("1");
        arc.setVerticalRadius("2");
        arc.setStartAngle("3");
        arc.setSwingAngle("4");
        assertEquals("1", arc.getHorizontalRadius());
        assertEquals("2", arc.getVerticalRadius());
        assertEquals("3", arc.getStartAngle());
        assertEquals("4", arc.getSwingAngle());

        // the arc accessors are only valid for arcTo commands
        XDDFPathCommand move = path.addMoveTo();
        assertThrows(IllegalStateException.class, move::getHorizontalRadius);
    }

    @Test
    void testPresetGeometryRejectsNull() {
        XDDFShapeProperties props = new XDDFShapeProperties(CTShapeProperties.Factory.newInstance());
        XDDFPresetGeometry2D preset = props.getOrCreatePresetGeometry2D();
        assertThrows(IllegalArgumentException.class, () -> preset.setGeometry(null));
    }

    @Test
    void testPathCommands() {
        XDDFShapeProperties props = new XDDFShapeProperties(CTShapeProperties.Factory.newInstance());
        XDDFPath path = props.getOrCreateCustomGeometry2D().addNewPath();
        path.setWidth(1000);
        path.setHeight(2000);

        path.addMoveTo().getPoint(0).setX(1);
        path.addMoveTo().getPoint(0).setY(2);
        path.addLineTo().getPoint(0).setX(3);
        path.addQuadBezierTo();
        path.addCubicBezierTo();
        path.addClosePath();

        assertEquals(1000, path.getWidth());
        assertEquals(2000, path.getHeight());
        assertEquals(6, path.countCommands());
        assertEquals(XDDFPathCommand.Type.MOVE_TO, path.getCommand(0).getType());
        assertEquals(XDDFPathCommand.Type.LINE_TO, path.getCommand(2).getType());
        assertEquals(XDDFPathCommand.Type.QUAD_BEZIER_TO, path.getCommand(3).getType());
        assertEquals(2, path.getCommand(3).getPoints().size());
        assertEquals(XDDFPathCommand.Type.CUBIC_BEZIER_TO, path.getCommand(4).getType());
        assertEquals(3, path.getCommand(4).getPoints().size());
        assertEquals(XDDFPathCommand.Type.CLOSE, path.getCommand(5).getType());

        assertEquals("1", path.getCommand(0).getPoint(0).getX());
        assertEquals("2", path.getCommand(1).getPoint(0).getY());
        assertEquals("3", path.getCommand(2).getPoint(0).getX());

        path.removeCommand(5);
        assertEquals(5, path.countCommands());
    }

    @Test
    void testGroupTransform() {
        XDDFGroupShapeProperties props = new XDDFGroupShapeProperties();
        assertNull(props.getGroupTransform2D());

        XDDFGroupTransform2D transform = props.getOrCreateGroupTransform2D();
        assertSame(transform.getXmlObject(), props.getOrCreateGroupTransform2D().getXmlObject());

        transform.setOffset(new XDDFPoint2D(100, 200));
        transform.setExtension(new XDDFPositiveSize2D(300, 400));
        transform.setChildOffset(new XDDFPoint2D(500, 600));
        transform.setChildExtension(new XDDFPositiveSize2D(700, 800));
        transform.setRotation(90.0);
        transform.setFlipVertical(true);

        XDDFGroupTransform2D reread = props.getGroupTransform2D();
        assertEquals(100, reread.getOffset().getX());
        assertEquals(200, reread.getOffset().getY());
        assertEquals(300, reread.getExtension().getX());
        assertEquals(400, reread.getExtension().getY());
        assertEquals(500, reread.getChildOffset().getX());
        assertEquals(600, reread.getChildOffset().getY());
        assertEquals(700, reread.getChildExtension().getX());
        assertEquals(800, reread.getChildExtension().getY());
        assertEquals(90.0, reread.getRotation(), 0.001);
        assertEquals(Boolean.TRUE, reread.getFlipVertical());

        transform.setChildOffset(null);
        assertNull(props.getGroupTransform2D().getChildOffset());
    }

    @Test
    void testGroupShapeProperties() {
        XDDFGroupShapeProperties props = new XDDFGroupShapeProperties(CTGroupShapeProperties.Factory.newInstance());
        assertNull(props.getBlackWhiteMode());
        assertNull(props.getFillProperties());

        props.setBlackWhiteMode(BlackWhiteMode.BLACK_WHITE);
        assertEquals(BlackWhiteMode.BLACK_WHITE, props.getBlackWhiteMode());

        props.setFillProperties(new XDDFSolidFillProperties(XDDFColor.from(PresetColor.RED)));
        assertTrue(props.getFillProperties() instanceof XDDFSolidFillProperties);

        props.setFillProperties(new XDDFNoFillProperties());
        assertTrue(props.getFillProperties() instanceof XDDFNoFillProperties);

        props.setFillProperties(null);
        assertNull(props.getFillProperties());

        assertNotNull(props.getOrCreateEffectList());
        assertNotNull(props.getOrCreateEffectContainer());
        // effectLst and effectDag are a choice
        assertNull(props.getEffectList());
        assertNotNull(props.getOrCreateScene3D());
        assertNotNull(props.getOrCreateExtensionList());
    }

    @Test
    void testPresetGeometryConversion() {
        assertEquals(PresetGeometry.RECTANGLE, PresetGeometry.fromOoxmlId(PresetGeometry.RECTANGLE.getOoxmlId()));
        assertEquals(PresetGeometry.LINE, PresetGeometry.fromOoxmlId(PresetGeometry.LINE.getOoxmlId()));
        assertEquals(PresetGeometry.ROUND_RECTANGLE, PresetGeometry.fromOoxmlId(PresetGeometry.ROUND_RECTANGLE.getOoxmlId()));
        assertNull(PresetGeometry.fromOoxmlId(-1));
        assertEquals("rect", PresetGeometry.RECTANGLE.getOoxmlName());
        assertEquals("line", PresetGeometry.LINE.getOoxmlName());
        assertEquals("smileyFace", PresetGeometry.SMILEY_FACE.getOoxmlName());
    }
}
