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
package org.apache.poi.openxml4j.opc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.junit.jupiter.api.Test;

class TestPackagingURIHelper {

    /**
     * Test relativizePartName() method.
     */
    @Test
    void testRelativizeURI() throws Exception {
        URI uri1 = new URI("/word/document.xml");
        URI uri2 = new URI("/word/media/image1.gif");
        URI uri3 = new URI("/word/media/image1.gif#Sheet1!A1");
        URI uri4 = new URI("#'My%20Sheet1'!A1");

        // Document to image is down a directory
        URI retURI1to2 = PackagingURIHelper.relativizeURI(uri1, uri2);
        assertEquals("media/image1.gif", retURI1to2.getPath());
        // Image to document is up a directory
        URI retURI2to1 = PackagingURIHelper.relativizeURI(uri2, uri1);
        assertEquals("../document.xml", retURI2to1.getPath());

        // Document and CustomXML parts totally different [Julien C.]
        URI uriCustomXml = new URI("/customXml/item1.xml");
        URI uriRes = PackagingURIHelper.relativizeURI(uri1, uriCustomXml);
        assertEquals("../customXml/item1.xml", uriRes.toString());

        // Document to itself is the same place (empty URI)
        URI retURI2 = PackagingURIHelper.relativizeURI(uri1, uri1);
        // YK: the line below used to assert empty string which is wrong
        // if source and target are the same they should be relaitivized as the last segment,
        // see Bugzilla 51187
        assertEquals("document.xml", retURI2.getPath());

        // relativization against root
        URI root = new URI("/");
        uriRes = PackagingURIHelper.relativizeURI(root, uri1);
        assertEquals("/word/document.xml", uriRes.toString());

        //URI compatible with MS Office and OpenOffice: leading slash is removed
        uriRes = PackagingURIHelper.relativizeURI(root, uri1, true);
        assertNotNull(uriRes);
        assertEquals("word/document.xml", uriRes.toString());

        //preserve URI fragments
        uriRes = PackagingURIHelper.relativizeURI(uri1, uri3, true);
        assertNotNull(uriRes);
        assertEquals("media/image1.gif#Sheet1!A1", uriRes.toString());
        assertNotNull(uriRes);
        uriRes = PackagingURIHelper.relativizeURI(root, uri4, true);
        assertNotNull(uriRes);
        assertEquals("#'My%20Sheet1'!A1", uriRes.toString());
    }

    @Test
    void testRelativizeURIPercentEncoded() throws Exception {
        URI doc = new URI("/word/document.xml");
        URI encodedMedia = new URI("/word/media/my%20image.png");
        URI encodedCustomXml = new URI("/customXml/my%20item.xml");
        URI encodedDoc = new URI("/word/my%20doc.xml");
        URI root = new URI("/");

        URI down = PackagingURIHelper.relativizeURI(doc, encodedMedia, true);
        assertNotNull(down, "relativizing down to percent-encoded target should not return null");
        assertEquals("media/my%20image.png", down.toASCIIString(), "downward percent-encoded target");

        URI up = PackagingURIHelper.relativizeURI(encodedMedia, doc, true);
        assertNotNull(up, "relativizing up from percent-encoded source should not return null");
        assertEquals("../document.xml", up.toASCIIString(), "upward from percent-encoded source");

        URI across = PackagingURIHelper.relativizeURI(doc, encodedCustomXml, true);
        assertNotNull(across, "relativizing across directories to percent-encoded target should not return null");
        assertEquals("../customXml/my%20item.xml", across.toASCIIString(),
                "cross-directory percent-encoded target");

        URI self = PackagingURIHelper.relativizeURI(encodedDoc, encodedDoc, true);
        assertNotNull(self, "relativizing percent-encoded URI against itself should not return null");
        assertEquals("my%20doc.xml", self.toASCIIString(), "self-reference percent-encoded target");

        URI fromRoot = PackagingURIHelper.relativizeURI(root, encodedDoc, true);
        assertNotNull(fromRoot, "relativizing from root to percent-encoded target should not return null");
        assertEquals("word/my%20doc.xml", fromRoot.toASCIIString(),
                "root-relative percent-encoded target");
    }

    @Test
    void testPercentEncodedRelationshipRoundTrips() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (OPCPackage pkg = OPCPackage.create(out)) {
            PackagePartName docName = PackagingURIHelper.createPartName("/word/my%20doc.xml");
            PackagePartName mediaName = PackagingURIHelper.createPartName("/word/media/my%20image.png");
            PackagePart docPart = pkg.createPart(docName, ContentTypes.XML);
            try (OutputStream os = docPart.getOutputStream()) {
                os.write("<doc/>".getBytes(StandardCharsets.UTF_8));
            }
            PackagePart mediaPart = pkg.createPart(mediaName, ContentTypes.IMAGE_PNG);
            try (OutputStream os = mediaPart.getOutputStream()) {
                os.write(new byte[]{1, 2, 3});
            }
            pkg.addRelationship(docName, TargetMode.INTERNAL, PackageRelationshipTypes.CORE_DOCUMENT);
            docPart.addRelationship(mediaName, TargetMode.INTERNAL, PackageRelationshipTypes.IMAGE_PART);
        }

        try (OPCPackage reopened = OPCPackage.open(new ByteArrayInputStream(out.toByteArray()))) {
            PackagePart docPart = reopened.getPart(PackagingURIHelper.createPartName("/word/my%20doc.xml"));
            assertNotNull(docPart, "reopened percent-encoded document part");
            PackageRelationshipCollection rels = docPart.getRelationshipsByType(PackageRelationshipTypes.IMAGE_PART);
            assertEquals(1, rels.size(), "reopened image relationship count");
            assertEquals(new URI("/word/media/my%20image.png"), rels.getRelationship(0).getTargetURI(),
                    "reopened percent-encoded image relationship target");
        }
    }

    /**
     * Test createPartName(String, y)
     */
    @Test
    void testCreatePartNameRelativeString()
            throws InvalidFormatException {
        PackagePartName partNameToValid = PackagingURIHelper
                .createPartName("/word/media/image1.gif");

        OPCPackage pkg = OPCPackage.create("DELETEIFEXISTS.docx");
        // Base part
        PackagePartName nameBase = PackagingURIHelper
                .createPartName("/word/document.xml");
        PackagePart partBase = pkg.createPart(nameBase, ContentTypes.XML);
        // Relative part name
        PackagePartName relativeName = PackagingURIHelper.createPartName(
                "media/image1.gif", partBase);
        assertEquals(partNameToValid, relativeName, "The part name must be equal to " + partNameToValid.getName());
        pkg.revert();
    }

    /**
     * Test createPartName(URI, y)
     */
    @Test
    void testCreatePartNameRelativeURI() throws Exception {
        PackagePartName partNameToValid = PackagingURIHelper
                .createPartName("/word/media/image1.gif");

        OPCPackage pkg = OPCPackage.create("DELETEIFEXISTS.docx");
        // Base part
        PackagePartName nameBase = PackagingURIHelper
                .createPartName("/word/document.xml");
        PackagePart partBase = pkg.createPart(nameBase, ContentTypes.XML);
        // Relative part name
        PackagePartName relativeName = PackagingURIHelper.createPartName(
                new URI("media/image1.gif"), partBase);
        assertEquals(partNameToValid, relativeName, "The part name must be equal to " + partNameToValid.getName());
        pkg.revert();
    }

    @Test
    void testCreateURIFromString() throws Exception {
        String[] href = {
                "..\\\\\\cygwin\\home\\yegor\\.vim\\filetype.vim",
                "..\\Program%20Files\\AGEIA%20Technologies\\v2.3.3\\NxCooking.dll",
                "file:///D:\\seva\\1981\\r810102ns.mp3",
                "..\\cygwin\\home\\yegor\\dinom\\%5baccess%5d.2010-10-26.log",
                "#'Instructions (Text)'!B21",
                "#'性'!B21",
                "javascript://",
                "#ctl||rId16||cmdAddAction||_x0000_i1029"
        };

        for(String s : href){
            URI uri = PackagingURIHelper.toURI(s);
            assertNotNull(uri);
        }
    }

    @Test
    void test53734() throws Exception {
        URI uri = PackagingURIHelper.toURI("javascript://");
        // POI appends a trailing slash tpo avoid "Expected authority at index 13: javascript://"
        // https://issues.apache.org/bugzilla/show_bug.cgi?id=53734
        assertEquals("javascript:///", uri.toASCIIString());
    }

    @Test
    void testIsRelationshipPartURI() throws Exception {
        assertTrue(PackagingURIHelper.isRelationshipPartURI(new URI("/_rels/.rels")));
        assertTrue(PackagingURIHelper.isRelationshipPartURI(new URI("/word/_rels/document.xml.rels")));
        // the '.' before "rels" matches any character
        assertTrue(PackagingURIHelper.isRelationshipPartURI(new URI("/_relsxrels")));
        assertTrue(PackagingURIHelper.isRelationshipPartURI(new URI("/_rels.rels")));
        assertFalse(PackagingURIHelper.isRelationshipPartURI(new URI("/_relsrels")));
        assertFalse(PackagingURIHelper.isRelationshipPartURI(new URI("/word/document.xml")));
        assertFalse(PackagingURIHelper.isRelationshipPartURI(new URI("/_rels/x%0A.rels")));
    }

    /**
     * The regex this used to be checked with backtracked quadratically on "_rels" repeated
     */
    @Test
    void testIsRelationshipPartURISlowness() throws Exception {
        URI uri = new URI("_rels".repeat(40_000) + "x");
        Boolean result = assertTimeoutPreemptively(Duration.ofSeconds(10),
                () -> PackagingURIHelper.isRelationshipPartURI(uri));
        assertFalse(result);
    }
}
