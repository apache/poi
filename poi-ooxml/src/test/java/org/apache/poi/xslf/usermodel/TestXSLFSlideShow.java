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

import java.awt.Dimension;
import java.awt.Rectangle;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;

import org.apache.commons.io.output.UnsynchronizedByteArrayOutputStream;
import org.apache.poi.ooxml.POIXMLDocumentPart;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackagingURIHelper;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.sl.usermodel.PictureData;
import org.apache.poi.sl.usermodel.Placeholder;
import org.apache.poi.xslf.XSLFTestDataSamples;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.presentationml.x2006.main.CTCustomShow;
import org.openxmlformats.schemas.presentationml.x2006.main.CTSlideIdList;
import org.openxmlformats.schemas.presentationml.x2006.main.CTSlideRelationshipList;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TestXSLFSlideShow {
    @Test
    void testCreateSlide() throws IOException {
        try (XMLSlideShow ppt = new XMLSlideShow()) {
            assertEquals(0, ppt.getSlides().size());

            XSLFSlide slide1 = ppt.createSlide();
            assertEquals(1, ppt.getSlides().size());
            assertSame(slide1, ppt.getSlides().get(0));

            List<POIXMLDocumentPart> rels =  slide1.getRelations();
            assertEquals(1, rels.size());
            assertEquals(slide1.getSlideMaster().getLayout(SlideLayout.BLANK), rels.get(0));

            XSLFSlide slide2 = ppt.createSlide();
            assertEquals(2, ppt.getSlides().size());
            assertSame(slide2, ppt.getSlides().get(1));

            ppt.setSlideOrder(slide2, 0);
            assertSame(slide2, ppt.getSlides().get(0));
            assertSame(slide1, ppt.getSlides().get(1));

            try (XMLSlideShow ppt2 = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                assertEquals(2, ppt2.getSlides().size());
                rels = ppt2.getSlides().get(0).getRelations();
                assertNotNull(rels);
            }
        }
    }

    @Test
    void testRemoveSlide() throws IOException {
        try (XMLSlideShow ppt = new XMLSlideShow()) {
            assertEquals(0, ppt.getSlides().size());

            XSLFSlide slide1 = ppt.createSlide();
            XSLFSlide slide2 = ppt.createSlide();

            assertEquals(2, ppt.getSlides().size());
            assertSame(slide1, ppt.getSlides().get(0));
            assertSame(slide2, ppt.getSlides().get(1));

            XSLFSlide removedSlide = ppt.removeSlide(0);
            assertSame(slide1, removedSlide);

            assertEquals(1, ppt.getSlides().size());
            assertSame(slide2, ppt.getSlides().get(0));

            try (XMLSlideShow ppt2 = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                assertEquals(1, ppt2.getSlides().size());

                // Check that the slide is actually removed from the package.
                String slidePartRegEx = "/ppt/slides/slide[0-9]+\\.xml";
                List<PackagePart> slideParts = ppt2.getPackage().getPartsByName(Pattern.compile(slidePartRegEx));
                assertEquals(1, slideParts.size());
            }
        }
    }


    /**
     * This test ensures that if a slide (with notes) is removed, that it
     * is ACTUALLY removed (including the notes), and not left orphaned
     * when the PPTX is later written.
     *
     * @throws IOException If there is an I/O issue during the test.
     */
    @Test
    void testRemoveSlideThatHasNotes() throws IOException {
        try (XMLSlideShow ppt = new XMLSlideShow()) {
            assertEquals(0, ppt.getSlides().size());

            XSLFSlide slide1 = ppt.createSlide();
            XSLFSlide slide2 = ppt.createSlide();

            XSLFNotes note = ppt.getNotesSlide(slide1);
            for (XSLFTextShape shape : note.getPlaceholders()) {
                if (shape.getTextType() == Placeholder.BODY) {
                    shape.setText("Some notes");
                    break;
                }
            }

            assertEquals(2, ppt.getSlides().size());
            assertSame(slide1, ppt.getSlides().get(0));
            assertSame(slide2, ppt.getSlides().get(1));

            XSLFSlide removedSlide = ppt.removeSlide(0);
            assertSame(slide1, removedSlide);

            assertEquals(1, ppt.getSlides().size());
            assertSame(slide2, ppt.getSlides().get(0));

            try (XMLSlideShow ppt2 = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                assertEquals(1, ppt2.getSlides().size());

                // Check that the slide is actually removed from the package.
                String slidePartRegEx = "/ppt/slides/slide[0-9]+\\.xml";
                List<PackagePart> slideParts = ppt2.getPackage().getPartsByName(Pattern.compile(slidePartRegEx));
                assertEquals(1, slideParts.size());

                // Check that there is no note slide part.
                String notePartRegEx = "/ppt/notesSlides/notesSlide[0-9]+\\.xml";
                List<PackagePart> noteParts = ppt2.getPackage().getPartsByName(Pattern.compile(notePartRegEx));
                assertEquals(0, noteParts.size());
            }
        }
    }


    /**
     * This test ensures that if a slide (with notes and images) is removed, that it
     * is ACTUALLY removed (including the notes and images), and not left orphaned
     * when the PPTX is later written.
     *
     * @throws IOException If there is an I/O issue during the test.
     */
    @Test
    void testRemoveSlideThatHasNotesAndImages() throws IOException {
        try (XMLSlideShow ppt = new XMLSlideShow()) {
            assertEquals(0, ppt.getSlides().size());

            XSLFSlide slide1 = ppt.createSlide();
            XSLFSlide slide2 = ppt.createSlide();

            // NOTE: This image is INVALID but this doesnt matter for THIS test.
            XSLFPictureData pictData = ppt.addPicture(
                    new ByteArrayInputStream(new byte[] { 00, 01, 02 }), PictureData.PictureType.PNG);
            XSLFPictureShape picShape = slide1.createPicture(pictData);
            picShape.setAnchor(new Rectangle(10, 10, 200, 100));

            XSLFNotes note = ppt.getNotesSlide(slide1);
            for (XSLFTextShape shape : note.getPlaceholders()) {
                if (shape.getTextType() == Placeholder.BODY) {
                    shape.setText("Some notes");
                    break;
                }
            }

            assertEquals(2, ppt.getSlides().size());
            assertSame(slide1, ppt.getSlides().get(0));
            assertSame(slide2, ppt.getSlides().get(1));

            XSLFSlide removedSlide = ppt.removeSlide(0);
            assertSame(slide1, removedSlide);

            assertEquals(1, ppt.getSlides().size());
            assertSame(slide2, ppt.getSlides().get(0));

            try (XMLSlideShow ppt2 = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                assertEquals(1, ppt2.getSlides().size());

                // Check that the slide is actually removed from the package.
                String slidePartRegEx = "/ppt/slides/slide[0-9]+\\.xml";
                List<PackagePart> slideParts = ppt2.getPackage().getPartsByName(Pattern.compile(slidePartRegEx));
                assertEquals(1, slideParts.size());

                // Check that there is no note slide part.
                String notePartRegEx = "/ppt/notesSlides/notesSlide[0-9]+\\.xml";
                List<PackagePart> noteParts = ppt2.getPackage().getPartsByName(Pattern.compile(notePartRegEx));
                assertEquals(0, noteParts.size());

                // Check that there is no image slide part.
                String imagePartRegEx = "/ppt/media/image[0-9]+\\.png";
                List<PackagePart> imageParts = ppt2.getPackage().getPartsByName(Pattern.compile(imagePartRegEx));
                assertEquals(0, imageParts.size());
            }
        }
    }

    /**
     * This test ensures that if a slide (with notes and images [inside a group])
     * is removed, that it is ACTUALLY removed (including the notes and images),
     * and not left orphaned when the PPTX is later written.
     *
     * @throws IOException If there is an I/O issue during the test.
     */
    @Test
    void testRemoveSlideThatHasNotesAndImagesInsideAGroup() throws IOException {
        try (XMLSlideShow  ppt = new XMLSlideShow()) {
            assertEquals(0, ppt.getSlides().size());

            XSLFSlide slide1 = ppt.createSlide();
            XSLFSlide slide2 = ppt.createSlide();

            XSLFGroupShape group = slide1.createGroup();

            // NOTE: This image is INVALID but this doesnt matter for THIS test.
            XSLFPictureData pictData = ppt.addPicture(
                    new ByteArrayInputStream(new byte[] { 00, 01, 02 }), PictureData.PictureType.PNG);
            XSLFPictureShape picShape = group.createPicture(pictData);
            picShape.setAnchor(new Rectangle(10, 10, 200, 100));

            XSLFNotes note = ppt.getNotesSlide(slide1);
            for (XSLFTextShape shape : note.getPlaceholders()) {
                if (shape.getTextType() == Placeholder.BODY) {
                    shape.setText("Some notes");
                    break;
                }
            }

            assertEquals(2, ppt.getSlides().size());
            assertSame(slide1, ppt.getSlides().get(0));
            assertSame(slide2, ppt.getSlides().get(1));

            XSLFSlide removedSlide = ppt.removeSlide(0);
            assertSame(slide1, removedSlide);

            assertEquals(1, ppt.getSlides().size());
            assertSame(slide2, ppt.getSlides().get(0));

            try (XMLSlideShow ppt2 = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                assertEquals(1, ppt2.getSlides().size());

                // Check that the slide is actually removed from the package.
                String slidePartRegEx = "/ppt/slides/slide[0-9]+\\.xml";
                List<PackagePart> slideParts = ppt2.getPackage().getPartsByName(Pattern.compile(slidePartRegEx));
                assertEquals(1, slideParts.size());

                // Check that there is no note slide part.
                String notePartRegEx = "/ppt/notesSlides/notesSlide[0-9]+\\.xml";
                List<PackagePart> noteParts = ppt2.getPackage().getPartsByName(Pattern.compile(notePartRegEx));
                assertEquals(0, noteParts.size());

                // Check that there is no image slide part.
                String imagePartRegEx = "/ppt/media/image[0-9]+\\.png";
                List<PackagePart> imageParts = ppt2.getPackage().getPartsByName(Pattern.compile(imagePartRegEx));
                imageParts.forEach(System.out::println);
                assertEquals(0, imageParts.size());
            }
        }
    }

    /**
     * This test ensures that the parts used by a removed slide's chart and SmartArt,
     * i.e. the embedded workbook and the diagram data, are not left orphaned.
     */
    @Test
    void testRemoveSlideThatHasChartAndSmartArt() throws IOException {
        try (XMLSlideShow ppt = XSLFTestDataSamples.openSampleDocument("pie-chart.pptx")) {
            ppt.removeSlide(0);
            try (XMLSlideShow ppt2 = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                assertEquals(0, ppt2.getPackage().getPartsByName(Pattern.compile("/ppt/(charts|embeddings)/.*")).size());
            }
        }

        try (XMLSlideShow ppt = XSLFTestDataSamples.openSampleDocument("smartart-simple.pptx")) {
            ppt.removeSlide(0);
            try (XMLSlideShow ppt2 = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                assertEquals(0, ppt2.getPackage().getPartsByName(Pattern.compile("/ppt/(diagrams|media)/.*")).size());
            }
        }
    }

    /**
     * The picture data of the slideshow must not list the pictures removed together with a slide,
     * whether they were used through a SmartArt diagram or directly by the slide.
     */
    @Test
    void testRemoveSlideUpdatesPictureData() throws IOException {
        try (XMLSlideShow ppt = XSLFTestDataSamples.openSampleDocument("smartart-simple.pptx")) {
            // the SmartArt image is the only picture of the deck
            byte[] data = ppt.getPictureData().get(0).getData();
            ppt.removeSlide(0);
            assertTrue(ppt.getPictureData().isEmpty());

            // adding the same image again creates a new part instead of returning the removed one
            XSLFPictureData pd = ppt.addPicture(data, PictureData.PictureType.JPEG);
            ppt.createSlide().createPicture(pd);
            try (XMLSlideShow ppt2 = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                XSLFPictureShape pic = (XSLFPictureShape) ppt2.getSlides().get(0).getShapes().get(0);
                assertArrayEquals(data, pic.getPictureData().getData());

                assertEquals(1, ppt2.getPictureData().size());
                ppt2.removeSlide(0);
                assertTrue(ppt2.getPictureData().isEmpty());
            }
        }
    }

    @Test
    void testDimension() throws IOException {
        try (XMLSlideShow  ppt = new XMLSlideShow()) {
            Dimension sz = ppt.getPageSize();
            assertEquals(720, sz.width);
            assertEquals(540, sz.height);
            ppt.setPageSize(new Dimension(792, 612));
            sz = ppt.getPageSize();
            assertEquals(792, sz.width);
            assertEquals(612, sz.height);
        }
    }

    @Test
    void testSlideMasters() throws IOException {
        try (XMLSlideShow  ppt = new XMLSlideShow()) {
            List<XSLFSlideMaster> masters = ppt.getSlideMasters();
            assertEquals(1, masters.size());

            XSLFSlide slide = ppt.createSlide();
            assertSame(masters.get(0), slide.getSlideMaster());
        }
    }

    @Test
    void testSlideLayout() throws IOException {
        try (XMLSlideShow  ppt = new XMLSlideShow()) {
            List<XSLFSlideMaster> masters = ppt.getSlideMasters();
            assertEquals(1, masters.size());

            XSLFSlide slide = ppt.createSlide();
            XSLFSlideLayout layout = slide.getSlideLayout();
            assertNotNull(layout);

            assertSame(masters.get(0), layout.getSlideMaster());
        }
    }

    @Test
    void testSlideLayoutNames() throws IOException {
        final String[] names = {
                "Blank", "Title Only", "Section Header", "Picture with Caption", "Title and Content",
                "Title Slide", "Title and Vertical Text", "Vertical Title and Text", "Comparison",
                "Two Content", "Content with Caption"
        };
        try (XMLSlideShow ppt = XSLFTestDataSamples.openSampleDocument("layouts.pptx")) {
            for (String name : names) {
                assertNotNull(ppt.findLayout(name));
            }
            final SlideLayout[] layTypes = {
                    SlideLayout.BLANK, SlideLayout.TITLE_ONLY, SlideLayout.SECTION_HEADER,
                    SlideLayout.PIC_TX, SlideLayout.TITLE_AND_CONTENT, SlideLayout.TITLE,
                    SlideLayout.VERT_TX, SlideLayout.VERT_TITLE_AND_TX, SlideLayout.TWO_TX_TWO_OBJ,
                    SlideLayout.TWO_OBJ, SlideLayout.OBJ_TX
            };
            for (SlideLayout sl : layTypes){
                assertNotNull(ppt.getSlideMasters().get(0).getLayout(sl));
            }
        }
    }

    /**
     * Test getting the first slide number, which defaults to 1.
     * The first slide number is stored in the presentation.xml part.
     */
    @Test
    void testGetFirstSlideNumberDefault() throws IOException {
        try (XMLSlideShow ppt = new XMLSlideShow()) {
            // Default value when attribute is not present should be 1 (as per OOXML standard and CTPresentation logic)
            assertEquals(1, ppt.getFirstSlideNumber());
        }
    }

    /**
     * Test setting, getting, and persisting the custom first slide number.
     */
    @Test
    void testSetAndPersistFirstSlideNumber() throws IOException {
        final int customStartNum = 5;
        final int zeroStartNum = 0;
        final int maxStartNum = 9999;

        try (XMLSlideShow ppt = new XMLSlideShow()) {
            // 1. Set to a custom positive number (e.g., 5)
            ppt.setFirstSlideNumber(customStartNum);
            assertEquals(customStartNum, ppt.getFirstSlideNumber());

            // Check persistence by writing out and reading back
            try (XMLSlideShow ppt2 = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                assertEquals(customStartNum, ppt2.getFirstSlideNumber(),
                        "The custom first slide number should persist after save/load.");
            }

            // 2. Set to minimum valid number (0)
            ppt.setFirstSlideNumber(zeroStartNum);
            assertEquals(zeroStartNum, ppt.getFirstSlideNumber());

            // 3. Set to maximum valid number (9999)
            ppt.setFirstSlideNumber(maxStartNum);
            assertEquals(maxStartNum, ppt.getFirstSlideNumber());
        }
    }

    /**
     * Test unsetting the first slide number, which should revert it to the default (1).
     */
    @Test
    void testUnsetFirstSlideNumber() throws IOException {
        try (XMLSlideShow ppt = new XMLSlideShow()) {
            // 1. Set a custom number
            ppt.setFirstSlideNumber(50);
            assertEquals(50, ppt.getFirstSlideNumber());

            // 2. Unset it
            ppt.unsetFirstSlideNumber();

            // It should return the default value (1) after unsetting
            assertEquals(1, ppt.getFirstSlideNumber(),
                    "Unsetting the first slide number should revert it to the default of 1.");

            // Check persistence after unsetting
            try (XMLSlideShow ppt2 = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                assertEquals(1, ppt2.getFirstSlideNumber(),
                        "The first slide number should remain the default (1) after unset and save/load.");
                // Ensure the attribute is actually removed from the CTPresentation object
                // Note: We access the internal object to confirm removal, which is acceptable in test code.
                assertFalse(ppt2.getCTPresentation().isSetFirstSlideNum(),
                        "The 'firstSlideNum' attribute should be unset (removed) in the XML.");
            }
        }
    }

    /**
     * Test that setting an invalid first slide number (outside [0, 9999]) throws an exception.
     */
    @Test
    void testSetFirstSlideNumberValidation() throws IOException {
        try (XMLSlideShow ppt = new XMLSlideShow()) {
            // Test case: Negative number
            assertThrows(IllegalArgumentException.class, () ->
                            ppt.setFirstSlideNumber(-1),
                    "Negative number should throw IllegalArgumentException.");

            // Test case: Number greater than 9999
            assertThrows(IllegalArgumentException.class, () ->
                            ppt.setFirstSlideNumber(10000),
                    "Number greater than 9999 should throw IllegalArgumentException.");

            // Ensure the value hasn't changed from the default after failed attempts
            assertEquals(1, ppt.getFirstSlideNumber());
        }
    }

    @Test
    void addPictureWithCollidingChecksum() throws IOException {
        // "plumless" and "buckeroo" have the same CRC32
        byte[] data1 = "plumless".getBytes(StandardCharsets.US_ASCII);
        byte[] data2 = "buckeroo".getBytes(StandardCharsets.US_ASCII);
        try (XMLSlideShow ppt = new XMLSlideShow()) {
            XSLFPictureData pic1 = ppt.addPicture(data1, PictureData.PictureType.PNG);
            assertSame(pic1, ppt.findPictureData(data1));
            assertNull(ppt.findPictureData(data2));

            XSLFPictureData pic2 = ppt.addPicture(data2, PictureData.PictureType.PNG);
            assertNotSame(pic1, pic2);
            assertArrayEquals(data2, pic2.getData());
            assertEquals(2, ppt.getPictureData().size());

            // real duplicates are still reused, also past a colliding entry
            assertSame(pic1, ppt.addPicture(data1, PictureData.PictureType.PNG));
            assertSame(pic2, ppt.addPicture(data2, PictureData.PictureType.PNG));
            assertEquals(2, ppt.getPictureData().size());

            // pictures loaded from a file have no cached checksum yet
            try (XMLSlideShow ppt2 = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                XSLFPictureData readPic1 = ppt2.findPictureData(data1);
                XSLFPictureData readPic2 = ppt2.findPictureData(data2);
                assertNotNull(readPic1);
                assertNotNull(readPic2);
                assertNotSame(readPic1, readPic2);
                assertArrayEquals(data1, readPic1.getData());
                assertArrayEquals(data2, readPic2.getData());
            }
        }
    }

    @Test
    void changePictureDataOfLoadedSlideShow() throws IOException {
        byte[] data1 = "first".getBytes(StandardCharsets.US_ASCII);
        byte[] data2 = "second".getBytes(StandardCharsets.US_ASCII);
        byte[] data3 = "third".getBytes(StandardCharsets.US_ASCII);
        try (XMLSlideShow ppt = new XMLSlideShow()) {
            XSLFPictureData newPic = ppt.addPicture(data3, PictureData.PictureType.PNG);
            newPic.setData(data1);
            assertArrayEquals(data1, newPic.getData());
            assertSame(newPic, ppt.findPictureData(data1));
            try (XMLSlideShow ppt2 = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                XSLFPictureData pic = ppt2.findPictureData(data1);
                assertNotNull(pic);

                pic.setData(data2);
                assertArrayEquals(data2, pic.getData());
                assertNull(ppt2.findPictureData(data1));
                assertSame(pic, ppt2.findPictureData(data2));

                // writing to the part directly must not leave a stale checksum behind
                pic.getPackagePart().clear();
                try (OutputStream os = pic.getPackagePart().getOutputStream()) {
                    os.write(data3);
                }
                assertArrayEquals(data3, pic.getData());
                assertNull(ppt2.findPictureData(data2));
                assertSame(pic, ppt2.findPictureData(data3));
                assertEquals(1, ppt2.getPictureData().size());
            }
        }
    }

    private static XMLSlideShow threeSlides() {
        XMLSlideShow ppt = new XMLSlideShow();
        for (int i = 1; i <= 3; i++) {
            XSLFTextBox box = ppt.createSlide().createTextBox();
            box.setAnchor(new Rectangle(40, 40, 500, 60));
            box.setText("Slide " + i);
        }
        return ppt;
    }

    private static boolean hasPart(XMLSlideShow ppt, String name) throws Exception {
        return ppt.getPackage().containPart(PackagingURIHelper.createPartName(name));
    }

    /**
     * PowerPoint repairs a presentation with a custom show that has a slide which is not there
     */
    @Test
    void removeSlideOfCustomShowAndSection() throws Exception {
        try (XMLSlideShow ppt = XSLFTestDataSamples.openSampleDocument("sections-replies-saved-by-powerpoint.pptx")) {
            CTCustomShow show = ppt.getCTPresentation().addNewCustShowLst().addNewCustShow();
            show.setName("All, the second twice");
            show.setId(0);
            show.addNewSldLst();
            for (int index : new int[]{0, 1, 2, 1}) {
                show.getSldLst().addNewSld().setId(ppt.getRelationId(ppt.getSlides().get(index)));
            }
            assertEquals(2, ppt.getSections().get(1).getSlides().size());
            assertTrue(hasPart(ppt, "/ppt/comments/comment1.xml"));

            XSLFSlide first = ppt.getSlides().get(0);
            XSLFSlide third = ppt.getSlides().get(2);
            ppt.removeSlide(1);

            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                List<XSLFSlide> slides = pptIn.getSlides();
                assertEquals(2, slides.size());
                CTSlideRelationshipList shown = pptIn.getCTPresentation().getCustShowLst().getCustShowArray(0).getSldLst();
                assertEquals(2, shown.sizeOfSldArray());
                assertEquals(ppt.getRelationId(first), shown.getSldArray(0).getId());
                assertEquals(ppt.getRelationId(third), shown.getSldArray(1).getId());
                assertSame(slides.get(0), pptIn.getRelationById(shown.getSldArray(0).getId()));
                assertSame(slides.get(1), pptIn.getRelationById(shown.getSldArray(1).getId()));

                List<XSLFSection> sections = pptIn.getSections();
                assertEquals(List.of(slides.get(0)), sections.get(0).getSlides());
                assertEquals(List.of(slides.get(1)), sections.get(1).getSlides());
                assertEquals(1, sections.get(1).getCTSection().getSldIdLst().sizeOfSldIdArray());

                // the comments of the slide went with it, the authors of the presentation stay
                assertFalse(hasPart(pptIn, "/ppt/slides/slide2.xml"));
                assertFalse(hasPart(pptIn, "/ppt/comments/comment1.xml"));
                assertTrue(hasPart(pptIn, "/ppt/commentAuthors.xml"));
            }
        }
    }

    /**
     * A slide that another slide links to stayed in the package when it was removed
     */
    @Test
    void removeSlideThatIsLinkedTo() throws Exception {
        try (XMLSlideShow ppt = threeSlides()) {
            List<XSLFSlide> slides = ppt.getSlides();
            XSLFTextBox box = (XSLFTextBox) slides.get(0).getShapes().get(0);
            box.getTextParagraphs().get(0).getTextRuns().get(0).createHyperlink().linkToSlide(slides.get(2));
            XSLFAutoShape toThird = slides.get(0).createAutoShape();
            toThird.setAnchor(new Rectangle(40, 200, 100, 50));
            toThird.createHyperlink().linkToSlide(slides.get(2));
            XSLFAutoShape toSecond = slides.get(0).createAutoShape();
            toSecond.setAnchor(new Rectangle(240, 200, 100, 50));
            toSecond.createHyperlink().linkToSlide(slides.get(1));
            XSLFAutoShape toWeb = slides.get(1).createAutoShape();
            toWeb.setAnchor(new Rectangle(40, 200, 100, 50));
            toWeb.createHyperlink().setAddress("https://poi.apache.org/");
            assertTrue(hasPart(ppt, "/ppt/slides/slide3.xml"));

            ppt.removeSlide(2);
            assertFalse(hasPart(ppt, "/ppt/slides/slide3.xml"));
            assertNull(toThird.getHyperlink());
            assertNotNull(toSecond.getHyperlink());

            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                assertEquals(2, pptIn.getSlides().size());
                assertFalse(hasPart(pptIn, "/ppt/slides/slide3.xml"));
                XSLFSlide first = pptIn.getSlides().get(0);
                List<XSLFShape> shapes = first.getShapes();
                // the text and the shapes are still there, without their links to the removed slide
                XSLFTextBox boxIn = (XSLFTextBox) shapes.get(0);
                assertEquals("Slide 1", boxIn.getText());
                assertNull(boxIn.getTextParagraphs().get(0).getTextRuns().get(0).getHyperlink());
                assertNull(((XSLFAutoShape) shapes.get(1)).getHyperlink());
                // the other links are kept
                assertEquals("ppaction://hlinksldjump",
                        ((XSLFAutoShape) shapes.get(2)).getHyperlink().getXmlObject().getAction());
                assertSame(pptIn.getSlides().get(1),
                        first.getRelationById(((XSLFAutoShape) shapes.get(2)).getHyperlink().getXmlObject().getId()));
                assertEquals("https://poi.apache.org/",
                        ((XSLFAutoShape) pptIn.getSlides().get(1).getShapes().get(1)).getHyperlink().getAddress());
                for (POIXMLDocumentPart part : first.getRelations()) {
                    assertFalse(part instanceof XSLFSlide && part != pptIn.getSlides().get(1));
                }
            }
        }
    }

    /**
     * The entry of the slide list that was removed was the one at the index of the slide, which
     * is another slide's if an entry before it has no slide
     */
    @Test
    void removeSlideAfterEntryWithoutSlide() throws Exception {
        UnsynchronizedByteArrayOutputStream bos = UnsynchronizedByteArrayOutputStream.builder().get();
        String secondRelId;
        String thirdRelId;
        try (XMLSlideShow ppt = threeSlides()) {
            secondRelId = ppt.getRelationId(ppt.getSlides().get(1));
            thirdRelId = ppt.getRelationId(ppt.getSlides().get(2));
            ppt.write(bos);
        }
        // take the second slide away without its entry in the slide list
        OPCPackage pkg = OPCPackage.open(bos.toInputStream());
        pkg.getPart(PackagingURIHelper.createPartName("/ppt/presentation.xml")).removeRelationship(secondRelId);
        pkg.removePart(PackagingURIHelper.createPartName("/ppt/slides/slide2.xml"));

        try (XMLSlideShow ppt = new XMLSlideShow(pkg)) {
            assertEquals(2, ppt.getSlides().size());
            assertEquals(3, ppt.getCTPresentation().getSldIdLst().sizeOfSldIdArray());
            XSLFSlide first = ppt.getSlides().get(0);

            ppt.removeSlide(1);

            CTSlideIdList sldIdLst = ppt.getCTPresentation().getSldIdLst();
            assertEquals(2, sldIdLst.sizeOfSldIdArray());
            assertEquals(ppt.getRelationId(first), sldIdLst.getSldIdArray(0).getId2());
            assertEquals(secondRelId, sldIdLst.getSldIdArray(1).getId2());
            assertFalse(hasPart(ppt, "/ppt/slides/slide3.xml"));
            assertNull(ppt.getRelationById(thirdRelId));
        }
    }
}
