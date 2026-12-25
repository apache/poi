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

import static org.apache.poi.POITestCase.assertContains;
import static org.apache.poi.xslf.XSLFTestDataSamples.openSampleDocument;
import static org.apache.poi.xslf.XSLFTestDataSamples.writeOutAndReadBack;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.util.List;

import org.apache.poi.POIException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openxmlformats.schemas.presentationml.x2006.main.CTGroupShape;
import org.openxmlformats.schemas.presentationml.x2006.main.CTGroupShapeNonVisual;
import org.openxmlformats.schemas.presentationml.x2006.main.CTShape;
import org.openxmlformats.schemas.presentationml.x2006.main.CTShapeNonVisual;

/**
 * Groups of shapes in groups of shapes, nested to different depths, in each kind of sheet
 */
class TestXSLFNodeDepth {
    private static final String SLIDE = "slide";
    private static final String LAYOUT = "layout";
    private static final String MASTER = "master";
    private static final String NOTES = "notes";
    private static final String NOTES_MASTER = "notes master";
    private static final String HANDOUT_MASTER = "handout master";

    private static XSLFSheet sheet(XMLSlideShow ppt, String kind) {
        switch (kind) {
            case SLIDE:
                return ppt.getSlides().get(0);
            case LAYOUT:
                return ppt.getSlides().get(0).getSlideLayout();
            case MASTER:
                return ppt.getSlideMasters().get(0);
            case NOTES:
                return ppt.getNotesSlide(ppt.getSlides().get(0));
            case NOTES_MASTER:
                return ppt.getNotesMaster();
            case HANDOUT_MASTER:
                return ppt.getHandoutMaster();
            default:
                throw new IllegalArgumentException(kind);
        }
    }

    /** a presentation with a group in a group and so on in one of its sheets, and a shape in the innermost */
    private static XMLSlideShow presentationWithNestedGroups(String kind, int groups) throws IOException {
        XMLSlideShow ppt;
        if (HANDOUT_MASTER.equals(kind)) {
            // a handout master cannot be created, so this is one of a sample file
            ppt = openSampleDocument("prProps.pptx");
        } else {
            ppt = new XMLSlideShow();
            ppt.createSlide();
            ppt.getNotesSlide(ppt.getSlides().get(0));
        }
        CTGroupShape tree = sheet(ppt, kind).getSpTree();
        int id = 1000;
        for (int i = 0; i < groups; i++) {
            tree = tree.addNewGrpSp();
            CTGroupShapeNonVisual nonVisual = tree.addNewNvGrpSpPr();
            nonVisual.addNewCNvPr().setId(id++);
            nonVisual.getCNvPr().setName("group " + i);
            nonVisual.addNewCNvGrpSpPr();
            nonVisual.addNewNvPr();
            tree.addNewGrpSpPr();
        }
        CTShape shape = tree.addNewSp();
        CTShapeNonVisual nonVisual = shape.addNewNvSpPr();
        nonVisual.addNewCNvPr().setId(id);
        nonVisual.getCNvPr().setName("innermost");
        nonVisual.addNewCNvSpPr();
        nonVisual.addNewNvPr();
        shape.addNewSpPr();
        return ppt;
    }

    @ParameterizedTest
    @ValueSource(strings = {SLIDE, LAYOUT, MASTER, NOTES, NOTES_MASTER, HANDOUT_MASTER})
    void nestedGroupsWithinSupportedDepth(String kind) throws IOException {
        try (XMLSlideShow ppt1 = presentationWithNestedGroups(kind, 200);
             XMLSlideShow ppt2 = writeOutAndReadBack(ppt1)) {
            List<XSLFShape> shapes = sheet(ppt2, kind).getShapes();
            XSLFShape shape = shapes.get(shapes.size() - 1);
            for (int i = 0; i < 200; i++) {
                assertEquals("group " + i, shape.getShapeName());
                List<XSLFShape> inGroup = assertInstanceOf(XSLFGroupShape.class, shape).getShapes();
                assertEquals(1, inGroup.size());
                shape = inGroup.get(0);
            }
            assertEquals("innermost", shape.getShapeName());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {SLIDE, LAYOUT, MASTER, NOTES, NOTES_MASTER, HANDOUT_MASTER})
    void nestedGroupsBeyondSupportedDepth(String kind) throws IOException {
        // just over the maximum of 1000, and far over it
        for (int groups : new int[]{1000, 5000}) {
            try (XMLSlideShow ppt1 = presentationWithNestedGroups(kind, groups)) {
                Exception e = assertThrows(Exception.class, () -> {
                    try (XMLSlideShow ppt2 = writeOutAndReadBack(ppt1)) {
                        assertNotNull(sheet(ppt2, kind).getShapes());
                    }
                }, groups + " groups");
                Throwable cause = e;
                while (cause.getCause() != null) {
                    cause = cause.getCause();
                }
                assertInstanceOf(POIException.class, cause, groups + " groups: " + e);
                assertContains(cause.getMessage(), "Node depth exceeds maximum supported depth of 1000");
            }
        }
    }
}
