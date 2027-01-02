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

/* ====================================================================
   This product contains an ASLv2 licensed version of the OOXML signer
   package from the eID Applet project
   http://code.google.com/p/eid-applet/source/browse/trunk/README.txt
   Copyright (C) 2008-2014 FedICT.
   ================================================================= */
package org.apache.poi.poifs.crypt.dsig;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.arrayWithSize;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasProperty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.iterableWithSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStoreException;
import java.security.cert.X509CRL;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import javax.security.auth.x500.X500Principal;
import javax.xml.crypto.MarshalException;
import javax.xml.crypto.dsig.CanonicalizationMethod;
import javax.xml.crypto.dsig.DigestMethod;
import javax.xml.crypto.dsig.Reference;
import javax.xml.crypto.dsig.Transform;
import javax.xml.crypto.dsig.XMLSignatureException;
import javax.xml.crypto.dsig.XMLSignatureFactory;
import javax.xml.crypto.dsig.dom.DOMSignContext;
import javax.xml.crypto.dsig.dom.DOMValidateContext;
import javax.xml.crypto.dsig.spec.TransformParameterSpec;
import javax.xml.transform.TransformerException;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import javax.xml.xpath.XPathConstants;

import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream;
import org.apache.commons.compress.archivers.zip.ZipFile;
import org.apache.commons.io.input.UnsynchronizedByteArrayInputStream;
import org.apache.commons.io.output.UnsynchronizedByteArrayOutputStream;
import org.apache.jcp.xml.dsig.internal.dom.DOMSignedInfo;
import org.apache.logging.log4j.Logger;
import org.apache.poi.logging.PoiLogManager;
import org.apache.poi.EncryptedDocumentException;
import org.apache.poi.POIDataSamples;
import org.apache.poi.POITestCase;
import org.apache.poi.ooxml.POIXMLDocument;
import org.apache.poi.ooxml.POIXMLRelation;
import org.apache.poi.ooxml.util.DocumentHelper;
import org.apache.poi.ooxml.util.XPathHelper;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.openxml4j.opc.ContentTypes;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackageAccess;
import org.apache.poi.openxml4j.opc.PackageRelationshipTypes;
import org.apache.poi.openxml4j.opc.PackagingURIHelper;
import org.apache.poi.poifs.crypt.HashAlgorithm;
import org.apache.poi.poifs.crypt.dsig.DummyKeystore.KeyCertPair;
import org.apache.poi.poifs.crypt.dsig.facets.EnvelopedSignatureFacet;
import org.apache.poi.poifs.crypt.dsig.facets.KeyInfoSignatureFacet;
import org.apache.poi.poifs.crypt.dsig.facets.OOXMLSignatureFacet;
import org.apache.poi.poifs.crypt.dsig.facets.Office2010SignatureFacet;
import org.apache.poi.poifs.crypt.dsig.facets.SignatureFacet;
import org.apache.poi.poifs.crypt.dsig.facets.XAdESSignatureFacet;
import org.apache.poi.poifs.crypt.dsig.facets.XAdESXLSignatureFacet;
import org.apache.poi.poifs.crypt.dsig.services.RevocationData;
import org.apache.poi.poifs.crypt.dsig.services.RelationshipTransformService;
import org.apache.poi.poifs.crypt.dsig.services.RelationshipTransformService.RelationshipTransformParameterSpec;
import org.apache.poi.poifs.crypt.dsig.services.RevocationDataService;
import org.apache.poi.poifs.crypt.dsig.services.TimeStampService;
import org.apache.poi.poifs.crypt.dsig.services.TimeStampServiceValidator;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.util.IOUtils;
import org.apache.poi.util.XMLHelper;
import org.apache.poi.util.LocaleUtil;
import org.apache.poi.util.StringUtil;
import org.apache.poi.util.TempFile;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFClientAnchor;
import org.apache.poi.xssf.usermodel.XSSFRelation;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFSignatureLine;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.UnderlinePatterns;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFHyperlinkRun;
import org.apache.poi.xwpf.usermodel.XWPFRelation;
import org.apache.poi.xwpf.usermodel.XWPFSignatureLine;
import org.apache.xmlbeans.SystemProperties;
import org.apache.xmlbeans.XmlCursor;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlObject;
import org.bouncycastle.cert.ocsp.OCSPResp;
import org.etsi.uri.x01903.v13.DigestAlgAndValueType;
import org.etsi.uri.x01903.v13.EncapsulatedPKIDataType;
import org.etsi.uri.x01903.v13.QualifyingPropertiesType;
import org.etsi.uri.x01903.v13.UnsignedPropertiesType;
import org.etsi.uri.x01903.v13.UnsignedSignaturePropertiesType;
import org.etsi.uri.x01903.v13.XAdESTimeStampType;
import org.hamcrest.FeatureMatcher;
import org.hamcrest.Matcher;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.w3.x2000.x09.xmldsig.ObjectType;
import org.w3.x2000.x09.xmldsig.ReferenceType;
import org.w3.x2000.x09.xmldsig.SignatureDocument;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

class TestSignatureInfo {
    private static final Logger LOG = PoiLogManager.getLogger(TestSignatureInfo.class);
    private static final POIDataSamples testdata = POIDataSamples.getXmlDSignInstance();
    private static final String STORE_PASS = "test";

    @AfterAll
    public static void removeUserLocale() {
        LocaleUtil.resetUserLocale();
    }

    @BeforeAll
    public static void initXmlsec() {
        POITestCase.setImageIOCacheDir();

        // Set cal to now ... only set to fixed date for debugging ...
        LocaleUtil.resetUserLocale();
        LocaleUtil.resetUserTimeZone();

        // don't run this test when we are using older Xerces as it triggers an XML Parser backwards compatibility issue
        // in the xmlsec jar file
        String additionalJar = System.getProperty("additionaljar");
        //System.out.println("Having: " + additionalJar);
        assumeTrue(StringUtil.isBlank(additionalJar),
            "Not running TestSignatureInfo because we are testing with additionaljar set to " + additionalJar);

        System.setProperty("org.apache.xml.security.ignoreLineBreaks", "true");

        // Set line.separator for bug61182
        // System.setProperty("line.separator", "\n");
    }

    @Test
    void isSignedRelationship() {
        assertThat("http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles", isSignedType(true));
        assertThat("a/relationships/b/relationships/styles", isSignedType(true));
        assertThat("http://schemas.openxmlformats.org/officeDocument/2006/relationships/unknown", isSignedType(false));
        // '.' does not match line terminators, so only the first line's prefix is removed
        assertThat("x/relationships/a\nb/relationships/styles", isSignedType(false));
        assertThat("x\nb/relationships/customXml", isSignedType(true));

        // the old ".*/relationships/" regex backtracked quadratically on types without "/relationships/"
        String longType = "a".repeat(50_000);
        assertFalse(assertTimeoutPreemptively(Duration.ofSeconds(10), () -> RelationshipTypeFacet.isSigned(longType)));
    }

    private static class RelationshipTypeFacet extends OOXMLSignatureFacet {
        static boolean isSigned(String relationshipType) {
            return isSignedRelationship(relationshipType);
        }
    }

    @Disabled("This test is very sensitive, it breaks with every little change to the produced XML")
    @Test
    void bug61182() throws Exception {
        final String pfxInput =
            "H4sIAAAAAAAAAFXTfzzTeRwH8P2uGRmG6hKSmJh9a2HsuPy60VnHCEU6v86sieZH2Jr2qFl+s+ZHJ5tfUcfKb4uho/OjiFq1qTv5ceFyp0PqEK"+
            "fH4+66++Pz+Dwer9fj8f7r9cRzEd4QMBTPRWxDIM14ZN47NfAWsJgL34Bx4at4Lvwdngvd9b8KqgbjQpGbMXzzgRGovytVFTBEzIXU47kQCd4U"+
            "ofJPvHl8JwyTjRS55hbKoor3UJLDE1i/PcPKCBAIDATjQlKiK67XjVYdcnkZgD2txroiAUb8W9dtn57DvTsbM+3wIsdocXDEN7TdPKgaSl+tU1"+
            "xq9oqiB5yMaZCPho8uUEbFU9U6u3N7lEMLTJGeA0RfX+5FMRrpXPFrbrlJ8uNUCE2H247P28Ckyfqlsy32yeKg/HTbH5JpqUDNw2B32+SaiRw7"+
            "ofRMePUpaAoK7KYgmd5ZIc0rLLYjJBfOWCb28xlrGhbpJvdToFdqt5PXVjEz5YOJ6g7W0fskuKW9/iZP0yLEVpR9XkkHmb6tfpcE8YwCdWNCan"+
            "LvAsco25JdF1j2/FLAMVU79HdOex07main90dy40511OZtTGZ+TdVd3lKZ7D3clEg9hLESHwSNnZ6239X4yLM4xYSElQ/hqSbwdmiozYG9PhF2"+
            "Zf0XaZnxzTK0Iot+rJ3kYoxWTLE8DR9leV62Ywbtlg4mapYOxb3lT7fQ1x4EQ44flh2oFWSPLR8LMbsc6jzJsV6OZ3TrODjHEdw9W+8OD32vd8"+
            "XQ6iCaIHcrSOn6qS0TKLr786234eeSAhvAQbEsVn7vrvc/487Be/O2e/+5Y5zRq2zAtz6pfcNyraJNDqMW1inNkgJ3t3VESbZ3pNzyl3KHILs0"+
            "51dY6msDYSlWhw40TglXxj9rw95O6gFWIuN012W/vhS50jpKXcao4gc1aLaXtJXxirbRkpZ/0e7a0pD6TDa7+GxEdEEML3VGo9udD5YUKhU3y7"+
            "SzWAgN6WIEIglq7LilvCjqIVLIfg8CvVGL9f5iSsCDf5hef4vMxbyvcjINuy06gZu+iPYOWNxjfrwKGYzoqqotK2aywgYVrPMh0JovfkDuN95n"+
            "MdVlYHbN1Mnn4TxAwuv+u3AkBlDZvRUUCwoDMUGxeMNPhTaAgWl60xhhBgCBaEMgAACReMAav7n3x598IDYJ9GxGXRAwaPOT/kfO/1AgPqLQkp"+
            "MiIVaHthnUS4v2y32e2BjdMPyIImUTBW3cV3R5tjVQm0MOm+D2C5+bBW9vHLjLR4lun4toQiY3Ls/v4bES/OJ4EmpZk5xhL9i5ClofYZNEsxFn"+
            "An/q821Tg+Cq9Er4XYGQe8ogjjLJ2b7dUsJ3auFQFNUJF7Ke7yUL2EeYYxl6vz5l4q5u8704mRbFts1E1eWMp6WIy91GPrsVlRGvtuNERfrjfE"+
            "YtzUI3Flcv65zJUbUBEzUnTS0fEYso2XyToAl8kb251mUY2o2lJzv5dp/1htmcjeeP2MjxC+3S45ljx7jd52Pv9XAat+ryiauFOF7YgztkoWWD"+
            "h62tplPH1bzDV+d0NLdaE5AfVJ09HuUYTFS+iggtvT5Euyk+unj4N2XvzW91n+GNjtgWfKOHmkinUPvYRh70Jv+wlPJrVaT8mL7GxJLqDC9jbv"+
            "Gznoiae6es+wQejnk3XjU366MrK/zXxngBYj9J6NnXc9mMiTFLX8WqQ8iTelTAFs2NJzPoDzrBUz4JFIEOa6Dja6dULc68g1jFDTeEHZyra7RZ"+
            "2ElqGDEqcNRo3SNX6feMy9EF1GOyZK0Sa87KwjKw8aM68dpsIYjfLcTXaZ6atg0BKfMnl6axeUGEaIFSP7rzj9wjzumRbG3jgUVp2lX5AK/tsO"+
            "7R4TQX/9/H6RiN34c9KldmPZZGANXzzTajZS9mR2OSvlJ+F4AgSko4htrMAKFTBu51/5SWNsO1vlRaaG48ZRJ+8PzuHQMdvS36gNpRPi7jhF1S"+
            "H3B2ycI4y0VURv6SrqJNUY/X645ZFJQ+eBO+ptG7o8axf1dcqh2beiQk+GRTeZ37LVeUlaeo9vl1/+8tyBfyT2v5lFC5E19WdKIyCuZe7r99Px"+
            "D/Od4Qj0TA92+DQnbCQTCMy/wwse9O4gsEebkkpPIP5GBV3Q0YBsj75XE0uSFQ1tCZSW8bNa9MUJZ/nPBfExohHlgGAAA=";

        // Unix
        final String unixSignExp =
            "QkqTFQZjXagjRAoOWKpAGa8AR0rKqkSfBtfSWqtjBmTgyjarn+t2POHkpySIpheHAbg+90GKSH88ACMtPHbG7q" +
            "FL4gtgAD9Kjew6j16j0IRBwy145UlPrSLFMfF7YF7UlU1k1LBkIlRJ6Fv4MAJl6XspuzZOZIUmHZrWrdxycUQ=";

        // Windows
        final String winSignExp =
            "GmAlL7+bT1r3FsMHJOp3pKg8betblYieZTjhMIrPZPRBbSzjO7KsYRGNtr0aOE3qr8xzyYJN6/8QdF5X7pUEUc" +
            "2m8ctrm7s5o2vZTkAqk9ENJGDjBPXX7TnuVOiVeL1cJdtjHC2QpjtRwkFR+B54G6b1OXLOFuQpP3vqR3+/XXE=";

        // Mac
        final String macSignExp =
                "NZedY/LNTYU4nAUEUhIOg5+fKdgVtzRXKmdD3v+47E7Mb84oeiUGv9cCEE91DU3StF/JFIhjOJqavOzKnCsNcz" +
                        "NJ4j/inggUl1OJUsicqIGQnA7E8vzWnN1kf5lINgJLv+0PyrrX9sQZbItzxUpgqyOFYcD0trid+31nRt4wtaA=";



        Calendar cal = LocaleUtil.getLocaleCalendar(LocaleUtil.TIMEZONE_UTC);
        cal.clear();
        cal.setTimeZone(LocaleUtil.TIMEZONE_UTC);
        cal.set(2017, Calendar.JULY, 1);

        SignatureConfig signatureConfig = prepareConfig(pfxInput);
        signatureConfig.setExecutionTime(cal.getTime());

        SignatureInfo si = new SignatureInfo();
        si.setSignatureConfig(signatureConfig);

        UnsynchronizedByteArrayOutputStream bos = UnsynchronizedByteArrayOutputStream.builder().setBufferSize(100000).get();
        try (XSSFWorkbook wb1 = new XSSFWorkbook()) {
            wb1.createSheet().createRow(1).createCell(1).setCellValue("Test");
            wb1.write(bos);
        }

        try (OPCPackage pkg1 = OPCPackage.open(bos.toInputStream())) {
            si.setOpcPackage(pkg1);
            si.confirmSignature();
            assertTrue(si.verifySignature());
            bos.reset();
            pkg1.save(bos);
        }

        try (XSSFWorkbook wb2 = new XSSFWorkbook(bos.toInputStream())) {
            assertEquals("Test", wb2.getSheetAt(0).getRow(1).getCell(1).getStringCellValue());
            OPCPackage pkg2 = wb2.getPackage();
            si.setOpcPackage(pkg2);
            assertTrue(si.verifySignature());

            // xmlbeans adds line-breaks depending on the system setting, so we get different
            // test results on Unix/Mac/Windows
            // if the xml documents eventually change, this test needs to be run with the
            // separator set to the various system configurations
            String sep = SystemProperties.getProperty("line.separator");
            String signExp;
            assumeTrue(sep == null || "\n".equals(sep) || "\r\n".equals(sep) || "\r".equals(sep), "Hashes only known for Windows/Unix/Mac");
            signExp = (sep == null || "\n".equals(sep)) ? unixSignExp : ("\r\n".equals(sep)) ? winSignExp : macSignExp;

            String signAct = si.getSignatureParts().iterator().next().
                    getSignatureDocument().getSignature().getSignatureValue().getStringValue();
            assertEquals(signExp, signAct);
        }
    }

    @Test
    void office2007prettyPrintedRels() throws Exception {
        try (OPCPackage pkg = OPCPackage.open(testdata.getFile("office2007prettyPrintedRels.docx"), PackageAccess.READ)) {
            SignatureConfig sic = new SignatureConfig();
            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(sic);
            assertTrue(si.verifySignature(),
                    // add some details to find out why "verifySignature()" returns false sometimes
                    "Failed for " + System.getProperty("java.version") +
                            ": Verifying signature failed, hasNext: " + si.getSignatureParts().iterator().hasNext() + ": " +
                            (si.getSignatureParts().iterator().hasNext() ? si.getSignatureParts().iterator() : ""));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "hello-world-unsigned.docx",
        "hello-world-unsigned.pptx",
        "hello-world-unsigned.xlsx",
        "hello-world-office-2010-technical-preview-unsigned.docx"
    })
    void getSignerUnsigned(String testFile) throws Exception {
        List<X509Certificate> result = new ArrayList<>();
        try (OPCPackage pkg = OPCPackage.open(testdata.getFile(testFile), PackageAccess.READ)) {
            SignatureConfig sic = new SignatureConfig();
            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(sic);
            for (SignaturePart sp : si.getSignatureParts()) {
                if (sp.validate()) {
                    result.add(sp.getSigner());
                }
            }
            pkg.revert();
        }
        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @ParameterizedTest
    @CsvSource(value = {
        "hyperlink-example-signed.docx, true",
        "hello-world-signed.docx, true",
        "hello-world-signed.pptx, false",
        "hello-world-signed.xlsx, true",
        "hello-world-office-2010-technical-preview.docx, true",
        "ms-office-2010-signed.docx, true",
        "ms-office-2010-signed.pptx, false",
        "ms-office-2010-signed.xlsx, true",
        "Office2010-SP1-XAdES-X-L.docx, true",
        "signed.docx, true",
        "PPT2016withComment.pptx, false"
    })
    void getSigner(String testFile, boolean secureValidation) throws Exception {
        try (OPCPackage pkg = OPCPackage.open(testdata.getFile(testFile), PackageAccess.READ)) {
            SignatureConfig sic = new SignatureConfig();
            sic.setSecureValidation(secureValidation);
            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(sic);
            List<X509Certificate> result = new ArrayList<>();
            for (SignaturePart sp : si.getSignatureParts()) {
                if (sp.validate()) {
                    result.add(sp.getSigner());
                }
            }

            assertNotNull(result);
            assertEquals(1, result.size(), "test-file: " + testFile);
            X509Certificate signer = result.get(0);
            LOG.atDebug().log("signer: {}", signer.getSubjectX500Principal());

            boolean b = si.verifySignature();
            assertTrue(b, "test-file: " + testFile);
            pkg.revert();
        }
    }

    @Test
    void contentTypeChangeInvalidatesSignature() throws Exception {
        // the signed references carry the part content type as "?ContentType=...", because
        // [Content_Types].xml itself is not signed
        final String docType = XWPFRelation.DOCUMENT.getContentType();
        final String macroType = XWPFRelation.MACRO_DOCUMENT.getContentType();

        InputStream modified = rewriteSignedDocx(entries -> {
            assertThat(new String(entries.get("[Content_Types].xml"), StandardCharsets.UTF_8), containsString(docType));
            entries.put("[Content_Types].xml", replace(entries.get("[Content_Types].xml"), docType, macroType));
        });

        try (OPCPackage pkg = OPCPackage.open(modified)) {
            assertEquals(macroType, pkg.getPart(PackagingURIHelper.createPartName("/word/document.xml")).getContentType());
            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(new SignatureConfig());
            assertThat("a changed content type must invalidate the signature", si, verifiesAs(false));
        }
    }

    @Test
    void getMultiSigners() throws Exception {
        String testFile = "hello-world-signed-twice.docx";
        try (OPCPackage pkg = OPCPackage.open(testdata.getFile(testFile), PackageAccess.READ)) {
            SignatureConfig sic = new SignatureConfig();
            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(sic);
            List<X509Certificate> result = new ArrayList<>();
            for (SignaturePart sp : si.getSignatureParts()) {
                if (sp.validate()) {
                    result.add(sp.getSigner());
                }
            }

            assertNotNull(result);
            assertEquals(2, result.size(), "test-file: " + testFile);
            X509Certificate signer1 = result.get(0);
            X509Certificate signer2 = result.get(1);
            LOG.atDebug().log("signer 1: {}", signer1.getSubjectX500Principal());
            LOG.atDebug().log("signer 2: {}", signer2.getSubjectX500Principal());

            boolean b = si.verifySignature();
            assertTrue(b, "test-file: " + testFile);
            pkg.revert();
        }
    }

    @Test
    void testSignSpreadsheet() throws Exception {
        String testFile = "hello-world-unsigned.xlsx";
        try (OPCPackage pkg = OPCPackage.open(copy(testdata.getFile(testFile)), PackageAccess.READ_WRITE)) {
            sign(pkg);
        }
    }

    private static class CommitableWorkbook extends XSSFWorkbook {
        CommitableWorkbook(OPCPackage pkg) throws IOException {
            super(pkg);
        }
        @Override
        public void commit() throws IOException {
            super.commit();
        }
    }

    @Test
    void testManipulation() throws Exception {
        // sign & validate
        String testFile = "hello-world-unsigned.xlsx";
        try (OPCPackage pkg = OPCPackage.open(copy(testdata.getFile(testFile)), PackageAccess.READ_WRITE)) {
            sign(pkg);

            // manipulate
            try (CommitableWorkbook wb = new CommitableWorkbook(pkg)) {
                wb.setSheetName(0, "manipulated");
                // ... I don't know, why commit is protected ...
                wb.commit();

                // todo: test a manipulation on a package part, which is not signed
                // ... maybe in combination with #56164

                // validate
                SignatureConfig sic = new SignatureConfig();
                SignatureInfo si = new SignatureInfo();
                si.setOpcPackage(pkg);
                si.setSignatureConfig(sic);
                boolean b = si.verifySignature();
                assertFalse(b, "signature should be broken");
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"%s", "<x:wrap xmlns:x=\"urn:x\">%s</x:wrap>"})
    void testDuplicateRelationshipId(String wrapper) throws Exception {
        // add a second officeDocument relationship reusing the signed Id "rId1",
        // pointing to an unsigned part - the package model resolves rId1 to this one
        String rel = String.format(Locale.ROOT, wrapper, "<Relationship Id=\"rId1\" Type=\"" +
            PackageRelationshipTypes.CORE_DOCUMENT + "\" Target=\"word/tampered.xml\"/>");

        try (OPCPackage pkg = OPCPackage.open(modifySignedDocx(rel, true));
             XWPFDocument doc = new XWPFDocument(pkg)) {
            assertEquals("Tampered", doc.getParagraphs().get(0).getText());

            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(new SignatureConfig());
            assertThat("signature must not cover the substituted main part", si, verifiesAs(false));
        }
    }

    @Test
    void testAddedRelationshipIsNotSigned() throws Exception {
        // a second officeDocument relationship with a new Id, added after signing
        String rel = "<Relationship Id=\"rId0\" Type=\"" + PackageRelationshipTypes.CORE_DOCUMENT +
            "\" Target=\"word/tampered.xml\"/>";

        try (OPCPackage pkg = OPCPackage.open(modifySignedDocx(rel, true))) {
            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(new SignatureConfig());
            assertThat("a relationship added after signing must invalidate the signature", si, verifiesAs(false));
        }
    }

    @Test
    void testAddedRelationshipWithAnotherContentTypeCase() throws Exception {
        // the same added relationship, with the content type of the relationship parts written in
        // another case in the (unsigned) [Content_Types].xml - a media type is compared case
        // insensitively, so these are still the relationship parts of the package
        String rel = "<Relationship Id=\"rId0\" Type=\"" + PackageRelationshipTypes.CORE_DOCUMENT +
            "\" Target=\"word/tampered.xml\"/>";

        InputStream tampered = rewriteSignedDocx(entries -> {
            entries.put("_rels/.rels", replace(entries.get("_rels/.rels"), "</Relationships>", rel + "</Relationships>"));
            byte[] types = replace(entries.get("[Content_Types].xml"), ContentTypes.RELATIONSHIPS_PART,
                ContentTypes.RELATIONSHIPS_PART.toUpperCase(Locale.ROOT));
            entries.put("[Content_Types].xml", replace(types, "</Types>",
                "<Override PartName=\"/word/tampered.xml\" ContentType=\"" +
                XWPFRelation.DOCUMENT.getContentType() + "\"/></Types>"));
            entries.put("word/tampered.xml", replace(entries.get("word/document.xml"), "Hello world", "Tampered"));
        });

        try (OPCPackage pkg = OPCPackage.open(tampered);
             XWPFDocument doc = new XWPFDocument(pkg)) {
            assertEquals("Tampered", doc.getParagraphs().get(0).getText());
            assertThat(pkg.getPartsByContentType(ContentTypes.RELATIONSHIPS_PART), hasSize(3));

            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(new SignatureConfig());
            assertThat("the relationships are checked whatever the case of their content type", si, verifiesAs(false));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"_rels/.rels", "_RELS/.RELS"})
    void testAddedRelationshipWithAnotherContentType(String relsName) throws Exception {
        // sign with references which don't have the content type of the part, so that it isn't checked
        DummyKeystore ks = new DummyKeystore(STORE_PASS);
        KeyCertPair certPair = ks.createDummyKey();
        SignatureConfig sic = new SignatureConfig();
        sic.setKey(certPair.getKey());
        sic.setSigningCertificateChain(certPair.getX509Chain());
        sic.setSignatureFacets(Arrays.asList(new OOXMLSignatureFacet() {
            @Override
            protected void addManifestReferences(SignatureInfo signatureInfo, List<Reference> manifestReferences)
            throws XMLSignatureException {
                super.addManifestReferences(signatureInfo, manifestReferences);
                manifestReferences.replaceAll(ref -> signatureInfo.getSignatureFactory().newReference(
                    ref.getURI().replaceFirst("\\?.*", ""), ref.getDigestMethod(), ref.getTransforms(), null, null));
            }
        }, new KeyInfoSignatureFacet()));

        File signed = copy(testdata.getFile("hello-world-unsigned.docx"));
        try (OPCPackage pkg = OPCPackage.open(signed, PackageAccess.READ_WRITE)) {
            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(sic);
            si.confirmSignature();
        }
        try (OPCPackage pkg = OPCPackage.open(signed, PackageAccess.READ)) {
            assertThat(signatureInfo(pkg), verifiesAs(true));
        }

        // the package reads the relationships from the part with the matching name, ignoring case,
        // whatever the content type of that part is
        String rel = "<Relationship Id=\"rId0\" Type=\"" + PackageRelationshipTypes.CORE_DOCUMENT +
            "\" Target=\"word/document.xml\"/>";
        InputStream tampered = rewriteDocx(signed, entries -> {
            entries.put(relsName, replace(entries.remove("_rels/.rels"), "</Relationships>", rel + "</Relationships>"));
            entries.put("[Content_Types].xml", replace(entries.get("[Content_Types].xml"),
                ContentTypes.RELATIONSHIPS_PART, "application/xml"));
        });
        try (OPCPackage pkg = OPCPackage.open(tampered)) {
            assertThat(pkg.getRelationshipsByType(PackageRelationshipTypes.CORE_DOCUMENT), iterableWithSize(2));
            assertThat(pkg.getPartsByContentType(ContentTypes.RELATIONSHIPS_PART), hasSize(0));
            assertThat("the added relationship is not signed", signatureInfo(pkg), verifiesAs(false));
        }
    }

    @Test
    void testAddedRelationshipsOfNewTypes() throws Exception {
        // a header and comments added after signing to a document which has neither, so there is no
        // signed relationship of these types
        String ns = "xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"";
        String header = "<w:hdr " + ns + "><w:p><w:r><w:t>Added header</w:t></w:r></w:p></w:hdr>";
        String comments = "<w:comments " + ns + "><w:comment w:id=\"0\" w:author=\"a\"><w:p><w:r><w:t>Added comment" +
            "</w:t></w:r></w:p></w:comment></w:comments>";

        try (OPCPackage pkg = OPCPackage.open(rewriteSignedDocx(entries -> {
                addPart(entries, "word/document.xml", "word/header9.xml", XWPFRelation.HEADER, header);
            }));
             XWPFDocument doc = new XWPFDocument(pkg)) {
            assertEquals("Added header", doc.getHeaderList().get(0).getText().trim());
            assertThat("the added header is not signed", signatureInfo(pkg), verifiesAs(false));
        }
        try (OPCPackage pkg = OPCPackage.open(rewriteSignedDocx(entries -> {
                addPart(entries, "word/document.xml", "word/comments9.xml", XWPFRelation.COMMENT, comments);
            }));
             XWPFDocument doc = new XWPFDocument(pkg)) {
            assertThat(doc.getComments(), arrayWithSize(1));
            assertThat("the added comments are not signed", signatureInfo(pkg), verifiesAs(false));
        }
    }

    @Test
    void testAddedRelationshipsPart() throws Exception {
        // the signed worksheet has no relationships, so its relationships part is new too
        String comments = "<comments xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><authors>" +
            "<author>a</author></authors><commentList><comment ref=\"A1\" authorId=\"0\"><text><t>Added</t></text>" +
            "</comment></commentList></comments>";
        InputStream changed = rewriteDocx(testdata.getFile("ms-office-2010-signed.xlsx"), entries -> {
            assertThat(entries, not(hasKey("xl/worksheets/_rels/sheet1.xml.rels")));
            addPart(entries, "xl/worksheets/sheet1.xml", "xl/comments9.xml", XSSFRelation.SHEET_COMMENTS, comments);
        });
        try (OPCPackage pkg = OPCPackage.open(changed);
             XSSFWorkbook wb = new XSSFWorkbook(pkg)) {
            assertThat(wb.getSheetAt(0).getCellComments(), aMapWithSize(1));
            assertThat("the added comments are not signed", signatureInfo(pkg), verifiesAs(false));
        }
    }

    @ParameterizedTest
    @CsvSource({
        // types which no signer, or not every signer covers, so their absence in the signature
        // doesn't tell that they were added later
        "http://schemas.openxmlformats.org/officeDocument/2006/relationships/customXml, true",
        "http://schemas.openxmlformats.org/officeDocument/2006/relationships/presProps, true",
        "http://schemas.openxmlformats.org/officeDocument/2006/relationships/viewProps, true",
        "http://schemas.microsoft.com/office/2011/relationships/people, true",
        "http://schemas.openxmlformats.org/officeDocument/2006/relationships/footnotes, false",
        "http://schemas.microsoft.com/office/2006/relationships/vbaProject, false",
        "http://purl.oclc.org/ooxml/officeDocument/relationships/header, false"
    })
    void testAddedRelationshipType(String type, boolean valid) throws Exception {
        InputStream changed = rewriteSignedDocx(entries ->
            addRelationship(entries, "word/document.xml", "rId99", type, "/word/added.xml"));
        try (OPCPackage pkg = OPCPackage.open(changed)) {
            assertEquals(valid, signatureInfo(pkg).verifySignature());
        }
    }

    @Test
    void testAddedCustomXmlBesideSignedOne() throws Exception {
        // the signer of this document covers customXml relationships, so another one was added later
        InputStream changed = rewriteDocx(testdata.getFile("signed.docx"), entries ->
            addRelationship(entries, "word/document.xml", "rId99", PackageRelationshipTypes.CUSTOM_XML, "/word/added.xml"));
        try (OPCPackage pkg = OPCPackage.open(changed)) {
            assertThat(signatureInfo(pkg), verifiesAs(false));
        }
    }

    @Test
    void testRelationshipsOfUnsignedPart() throws Exception {
        // the relationships of a part which the signature leaves out are not signed either,
        // e.g. the image of a web extension
        InputStream changed = rewriteSignedDocx(entries -> {
            entries.put("[Content_Types].xml", replace(entries.get("[Content_Types].xml"), "</Types>",
                "<Override PartName=\"/word/webextension.xml\" ContentType=\"application/vnd.ms-office.webextension+xml\"/></Types>"));
            entries.put("word/webextension.xml", "<a/>".getBytes(StandardCharsets.UTF_8));
            addRelationship(entries, "word/document.xml", "rId99",
                "http://schemas.microsoft.com/office/2011/relationships/webextension", "webextension.xml");
            addRelationship(entries, "word/webextension.xml", "rId1", PackageRelationshipTypes.IMAGE_PART, "image9.png");
        });
        try (OPCPackage pkg = OPCPackage.open(changed)) {
            assertThat(signatureInfo(pkg), verifiesAs(true));
        }
    }

    @Test
    void testNonAsciiPartName() throws Exception {
        // the signature has the decoded part name, the package the encoded one
        File file = copy(testdata.getFile("hello-world-unsigned.docx"));
        InputStream renamed = rewriteDocx(file, entries -> {
            String name = "document%C3%A9.xml";
            entries.put("word/" + name, entries.remove("word/document.xml"));
            entries.put("word/_rels/" + name + ".rels", entries.remove("word/_rels/document.xml.rels"));
            entries.put("_rels/.rels", replace(entries.get("_rels/.rels"), "document.xml", name));
            entries.put("[Content_Types].xml", replace(entries.get("[Content_Types].xml"), "/document.xml", "/" + name));
        });
        try (OutputStream os = new FileOutputStream(file)) {
            IOUtils.copy(renamed, os);
        }
        try (OPCPackage pkg = OPCPackage.open(file, PackageAccess.READ_WRITE)) {
            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(prepareConfig(null));
            si.confirmSignature();
        }
        try (OPCPackage pkg = OPCPackage.open(file, PackageAccess.READ)) {
            assertThat(signatureInfo(pkg), verifiesAs(true));
        }
        InputStream changed = rewriteDocx(file, entries ->
            addRelationship(entries, "word/document%C3%A9.xml", "rId99", XWPFRelation.HEADER.getRelation(), "header9.xml"));
        try (OPCPackage pkg = OPCPackage.open(changed)) {
            assertThat(signatureInfo(pkg), verifiesAs(false));
        }
    }

    @Test
    void testValidationDetails() throws Exception {
        // the properties are the only content Office didn't sign
        try (OPCPackage pkg = OPCPackage.open(testdata.getFile("hello-world-signed.docx"), PackageAccess.READ)) {
            SignaturePart sp = signatureInfo(pkg).getSignatureParts().iterator().next();
            SignatureValidation result = sp.validateWithDetails();
            assertThat(result, hasValidity(true, true));
            assertEquals(List.of("/docProps/app.xml", "/docProps/core.xml"),
                unsignedParts(result));
            assertEquals(List.of("/ -> /docProps/app.xml", "/ -> /docProps/core.xml"),
                unsignedRelationships(result));
            assertEquals(sp.getSigner(), result.getSigner());
            assertEquals(sp.getCertChain(), result.getCertChain());
        }

        // the signature is valid, although it doesn't cover the custom xml
        try (OPCPackage pkg = OPCPackage.open(testdata.getFile("hello-world-office-2010-technical-preview.docx"), PackageAccess.READ)) {
            SignatureValidation result = signatureInfo(pkg).getSignatureParts().iterator().next().validateWithDetails();
            assertThat(result, hasValidity(true, true));
            assertEquals(List.of("/customXml/item1.xml", "/customXml/itemProps1.xml", "/docProps/app.xml", "/docProps/core.xml"),
                unsignedParts(result));
            assertEquals(List.of("/ -> /docProps/app.xml", "/ -> /docProps/core.xml",
                "/customXml/item1.xml -> /customXml/itemProps1.xml", "/word/document.xml -> /customXml/item1.xml"),
                unsignedRelationships(result));
        }
    }

    @Test
    void testValidationDetailsOfAddedPart() throws Exception {
        String header = "<w:hdr xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:p/></w:hdr>";
        InputStream changed = rewriteSignedDocx(entries ->
            addPart(entries, "word/document.xml", "word/header9.xml", XWPFRelation.HEADER, header));
        try (OPCPackage pkg = OPCPackage.open(changed)) {
            SignatureInfo si = signatureInfo(pkg);
            si.getSignatureConfig().setUpdateConfigOnValidate(true);
            SignaturePart sp = si.getSignatureParts().iterator().next();
            SignatureValidation result = sp.validateWithDetails();
            assertThat(result, hasValidity(false, true));
            assertEquals(List.of("/docProps/app.xml", "/docProps/core.xml", "/word/header9.xml"),
                unsignedParts(result));
            assertEquals(List.of("/ -> /docProps/app.xml", "/ -> /docProps/core.xml", "/word/document.xml -> /word/header9.xml"),
                unsignedRelationships(result));
            assertThat(result.getSigner(), is(notNullValue()));
            assertThat(result.getCertChain(), is(not(empty())));

            // these are for valid signatures only
            assertThat("validate()", sp.validate(), is(false));
            assertThat(sp.getSigner(), is(nullValue()));
            assertThat(sp.getCertChain(), is(nullValue()));
            assertThat(si.getSignatureConfig().getSigningCertificateChain(), is(nullValue()));
        }
    }

    @Test
    void testValidationDetailsOfChangedPart() throws Exception {
        InputStream changed = rewriteSignedDocx(entries ->
            entries.put("word/document.xml", replace(entries.get("word/document.xml"), "Hello world", "Changed")));
        try (OPCPackage pkg = OPCPackage.open(changed)) {
            SignatureValidation result = signatureInfo(pkg).getSignatureParts().iterator().next().validateWithDetails();
            assertThat(result, hasValidity(false, false));
            assertEquals(List.of(), result.getUnsignedParts());
            assertEquals(List.of(), result.getUnsignedRelationships());
            assertThat(result.getSigner(), is(nullValue()));
            assertEquals(List.of(), result.getCertChain());
        }
    }

    private static Matcher<SignatureInfo> verifiesAs(boolean valid) {
        return feature("verifySignature()", SignatureInfo::verifySignature, valid);
    }

    private static Matcher<SignatureInfo> hasUnresolved(boolean unresolved) {
        return feature("hasUnresolvedSignatures()", SignatureInfo::hasUnresolvedSignatures, unresolved);
    }

    private static Matcher<String> isSignedType(boolean signed) {
        return feature("isSignedRelationship()", RelationshipTypeFacet::isSigned, signed);
    }

    /** Matches the result of a method, which is named if it isn't the expected one */
    private static <T> Matcher<T> feature(String name, Function<? super T, Boolean> method, boolean expected) {
        return new FeatureMatcher<>(is(expected), name, name) {
            @Override
            protected Boolean featureValueOf(T actual) {
                return method.apply(actual);
            }
        };
    }

    private static Matcher<SignatureValidation> hasValidity(boolean valid, boolean signedContentValid) {
        return allOf(hasProperty("valid", is(valid)), hasProperty("signedContentValid", is(signedContentValid)));
    }

    private static List<String> unsignedParts(SignatureValidation result) {
        return result.getUnsignedParts().stream().map(p -> p.getPartName().getName()).sorted().toList();
    }

    private static List<String> unsignedRelationships(SignatureValidation result) {
        return result.getUnsignedRelationships().stream()
            .map(r -> r.getSourceURI() + " -> " + r.getTargetURI()).sorted().toList();
    }

    /** Adds the part {@code name} with a relationship from the part {@code source} */
    private static void addPart(Map<String, byte[]> entries, String source, String name, POIXMLRelation relation, String content) {
        entries.put(name, content.getBytes(StandardCharsets.UTF_8));
        entries.put("[Content_Types].xml", replace(entries.get("[Content_Types].xml"), "</Types>",
            "<Override PartName=\"/" + name + "\" ContentType=\"" + relation.getContentType() + "\"/></Types>"));
        addRelationship(entries, source, "rId99", relation.getRelation(), "/" + name);
    }

    /** Adds a relationship to the part {@code source}, and its relationships part if there is none */
    private static void addRelationship(Map<String, byte[]> entries, String source, String id, String type, String target) {
        int slash = source.lastIndexOf('/');
        String rels = source.substring(0, slash) + "/_rels" + source.substring(slash) + ".rels";
        entries.putIfAbsent(rels, ("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "</Relationships>").getBytes(StandardCharsets.UTF_8));
        entries.put(rels, replace(entries.get(rels), "</Relationships>", "<Relationship Id=\"" + id + "\" Type=\"" +
            type + "\" Target=\"" + target + "\"/></Relationships>"));
    }

    @Test
    void testForeignRelationshipElementIsIgnored() throws Exception {
        // an element named Relationship in another namespace is not a relationship,
        // neither for the package model nor for the relationship transform
        String rel = "<y:Relationship xmlns:y=\"urn:y\" Id=\"rId1\" Target=\"word/other.xml\"/>";

        try (OPCPackage pkg = OPCPackage.open(modifySignedDocx(rel, false));
             XWPFDocument doc = new XWPFDocument(pkg)) {
            assertEquals("Hello world", doc.getParagraphs().get(0).getText());

            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(new SignatureConfig());
            assertThat(si, verifiesAs(true));
        }
    }

    @Test
    void testLineBreakInSignedRelationshipTarget() throws Exception {
        // a line break in an attribute is read as a space, so the target becomes "word/document.xml "
        // (stored as /word/document.xml%20) - another part than the signed one
        InputStream modified = rewriteSignedDocx(entries -> {
            String target = "Target=\"word/document.xml\"";
            assertThat(new String(entries.get("_rels/.rels"), StandardCharsets.UTF_8), containsString(target));
            entries.put("_rels/.rels", replace(entries.get("_rels/.rels"), target, "Target=\"word/document.xml\n\""));
            entries.put("[Content_Types].xml", replace(entries.get("[Content_Types].xml"), "</Types>",
                "<Override PartName=\"/word/document.xml%20\" ContentType=\"" +
                XWPFRelation.DOCUMENT.getContentType() + "\"/></Types>"));
            entries.put("word/document.xml%20", replace(entries.get("word/document.xml"), "Hello world", "Tampered"));
        });

        try (OPCPackage pkg = OPCPackage.open(modified);
             XWPFDocument doc = new XWPFDocument(pkg)) {
            assertEquals("Tampered", doc.getParagraphs().get(0).getText());

            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(new SignatureConfig());
            assertThat("signature must not cover the substituted main part", si, verifiesAs(false));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
        // line breaks between the attributes
        "\r\n    Target=\"word/document.xml\"\r\n/>",
        // content of the Relationship element is not part of the transform output
        "Target=\"word/document.xml\">\r\n</Relationship>",
        "Target=\"word/document.xml\"><x:ext xmlns:x=\"urn:x\">text</x:ext></Relationship>"
    })
    void testSignedRelationshipFormatting(String reformatted) throws Exception {
        // the relationship transform digests the relationships, not how they are written
        InputStream modified = rewriteSignedDocx(entries -> {
            String target = "Target=\"word/document.xml\"/>";
            assertThat(new String(entries.get("_rels/.rels"), StandardCharsets.UTF_8), containsString(target));
            entries.put("_rels/.rels", replace(entries.get("_rels/.rels"), target, reformatted));
        });

        try (OPCPackage pkg = OPCPackage.open(modified)) {
            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(new SignatureConfig());
            assertThat(si, verifiesAs(true));
        }
    }

    @Test
    void testEmptyTargetModeOnSignedRelationship() throws Exception {
        // an empty TargetMode is not the absent attribute: the package reads it as an external
        // relationship, so the signed styles part is no longer part of the document
        InputStream modified = rewriteSignedDocx(entries -> {
            String rel = "Target=\"styles.xml\"/>";
            byte[] rels = entries.get("word/_rels/document.xml.rels");
            assertThat(new String(rels, StandardCharsets.UTF_8), containsString(rel));
            entries.put("word/_rels/document.xml.rels", replace(rels, rel, "Target=\"styles.xml\" TargetMode=\"\"/>"));
        });

        try (OPCPackage pkg = OPCPackage.open(modified);
             XWPFDocument doc = new XWPFDocument(pkg)) {
            assertNull(doc.getStyles(), "the styles part is not reachable through the relationship anymore");

            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(new SignatureConfig());
            assertThat("signature must not cover a relationship whose target mode was changed", si, verifiesAs(false));
        }
    }

    @Test
    void testRelationshipsGroupReference() throws Exception {
        // sign with an additional reference to the document relationships, which signs all
        // attachedTemplate relationships as a group - there is none of them when signing
        String templateType = "http://schemas.openxmlformats.org/officeDocument/2006/relationships/attachedTemplate";
        String relsName = "word/_rels/document.xml.rels";

        DummyKeystore ks = new DummyKeystore(STORE_PASS);
        KeyCertPair certPair = ks.createDummyKey();
        SignatureConfig sic = new SignatureConfig();
        sic.setKey(certPair.getKey());
        sic.setSigningCertificateChain(certPair.getX509Chain());
        sic.setSignatureFacets(Arrays.asList(new OOXMLSignatureFacet() {
            @Override
            protected void addManifestReferences(SignatureInfo signatureInfo, List<Reference> manifestReferences)
            throws XMLSignatureException {
                super.addManifestReferences(signatureInfo, manifestReferences);
                RelationshipTransformParameterSpec parameterSpec = new RelationshipTransformParameterSpec();
                parameterSpec.addRelationshipGroupReference(templateType);
                XMLSignatureFactory sigFac = signatureInfo.getSignatureFactory();
                try {
                    List<Transform> transforms = Arrays.asList(
                        sigFac.newTransform(RelationshipTransformService.TRANSFORM_URI, parameterSpec),
                        sigFac.newTransform(CanonicalizationMethod.INCLUSIVE, (TransformParameterSpec)null));
                    DigestMethod digestMethod = sigFac.newDigestMethod(signatureInfo.getSignatureConfig().getDigestMethodUri(), null);
                    manifestReferences.add(sigFac.newReference("/" + relsName +
                        "?ContentType=application/vnd.openxmlformats-package.relationships+xml", digestMethod, transforms, null, null));
                } catch (GeneralSecurityException e) {
                    throw new XMLSignatureException(e);
                }
            }
        }, new KeyInfoSignatureFacet()));

        File signed = copy(testdata.getFile("hello-world-unsigned.docx"));
        try (OPCPackage pkg = OPCPackage.open(signed, PackageAccess.READ_WRITE)) {
            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(sic);
            si.confirmSignature();
        }

        try (OPCPackage pkg = OPCPackage.open(signed, PackageAccess.READ)) {
            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(new SignatureConfig());
            assertThat(si, verifiesAs(true));
        }

        // a template relationship added after signing is one of the relationships signed as a group
        String rel = "<Relationship Id=\"rId99\" Type=\"" + templateType +
            "\" Target=\"https://example.com/template.dotm\" TargetMode=\"External\"/>";
        InputStream tampered = rewriteDocx(signed, entries -> entries.put(relsName,
            replace(entries.get(relsName), "</Relationships>", rel + "</Relationships>")));
        try (OPCPackage pkg = OPCPackage.open(tampered)) {
            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(new SignatureConfig());
            assertThat("a relationship of a type signed as a group must be covered by the digest", si, verifiesAs(false));
        }
    }

    @Test
    void testWrappedPackageObject() throws Exception {
        // the signed package object is moved into another ds:Object, where it still has the digest
        // the SignedInfo references, but its manifest isn't validated anymore
        InputStream modified = rewriteSignature(true, sig -> wrapInObject(signedObject(sig, "idPackageObject")));

        try (OPCPackage pkg = OPCPackage.open(modified);
             XWPFDocument doc = new XWPFDocument(pkg)) {
            assertEquals("Tampered", doc.getParagraphs().get(0).getText());

            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(new SignatureConfig());
            assertThat("the manifest of the signed package object must be validated", si, verifiesAs(false));
        }
    }

    @Test
    void testWrappedPackageObjectKeepsTheSignedDigests() throws Exception {
        // the same wrapping without touching a part: the XML signature itself still verifies, so
        // it has to be the manifest check which rejects the document
        InputStream modified = rewriteSignature(false, sig -> wrapInObject(signedObject(sig, "idPackageObject")));

        try (OPCPackage pkg = OPCPackage.open(modified)) {
            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(new SignatureConfig());
            assertTrue(validateXmlSignature(si), "wrapping must not change the SignedInfo digests");
            assertThat("the manifest of the signed package object must be validated", si, verifiesAs(false));
        }
    }

    @Test
    void testDuplicatePackageObjectId() throws Exception {
        // a second ds:Object with the Id of the signed one, so that #idPackageObject and the
        // getElementById lookups could each resolve to either of them
        InputStream modified = rewriteSignature(false, sig ->
            sig.appendChild(signedObject(sig, "idPackageObject").cloneNode(true)));

        try (OPCPackage pkg = OPCPackage.open(modified)) {
            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(new SignatureConfig());
            // the reference resolver gives up on the ambiguous Id instead of returning a verdict
            assertThrows(XMLSignatureException.class, () -> validateXmlSignature(si));
            assertThat("an Id must not be used by more than one element", si, verifiesAs(false));
        }
    }

    @Test
    void testSecondSignatureIsValidated() throws Exception {
        // a copy of the signature part, registered as a second signature of the same document
        try (OPCPackage pkg = OPCPackage.open(addSecondSignature("rId2", false))) {
            assertThat("a copy of a valid signature is valid as well", signatureInfo(pkg), verifiesAs(true));
        }

        // the same copy with a reference digest its signature value doesn't cover anymore, listed
        // after the original signature
        try (OPCPackage pkg = OPCPackage.open(addSecondSignature("rId2", true))) {
            assertEquals(List.of(true, false), partResults(pkg), "the second signature is the invalid one");
            assertThat("every signature of the package has to be validated", signatureInfo(pkg), verifiesAs(false));
        }

        // and listed before it, as which signature comes first follows from the ids of the
        // signature origin's relationships, i.e. from the document
        try (OPCPackage pkg = OPCPackage.open(addSecondSignature("rId0", true))) {
            assertEquals(List.of(false, true), partResults(pkg), "the first signature is the invalid one");
            assertThat("the position of a signature must not matter", signatureInfo(pkg), verifiesAs(false));
        }
    }

    @Test
    void testSignatureUnderSecondOriginIsValidated() throws Exception {
        // a second signature origin part, whose only signature is a copy of sig1.xml with a
        // reference digest its signature value doesn't cover anymore
        try (OPCPackage pkg = OPCPackage.open(addSecondSignatureOrigin())) {
            assertEquals(List.of(true, false), partResults(pkg),
                "the signature of the second origin is reached and is the invalid one");
            assertThat("every signature origin has to be followed", signatureInfo(pkg), verifiesAs(false));
        }
    }

    @Test
    void testUnresolvableSignatureIsNotValid() throws Exception {
        // a signature relationship whose target part isn't in the package, listed after the valid
        // signature, so that it is the last relationship the signature parts are taken from
        try (OPCPackage pkg = OPCPackage.open(addSignatureRelationship("rId2", "sig2.xml", false))) {
            assertEquals(List.of(true), partResults(pkg), "there is no part for the second signature");
            assertThat("a signature which can't be read is not valid", signatureInfo(pkg), verifiesAs(false));
        }

        // and listed before it, where it used to be skipped with nothing but a log message
        try (OPCPackage pkg = OPCPackage.open(addSignatureRelationship("rId0", "sig2.xml", false))) {
            assertEquals(List.of(true), partResults(pkg), "there is no part for the first signature");
            assertThat("the position of a signature must not matter", signatureInfo(pkg), verifiesAs(false));
        }

        // a signature outside of the package, which has no part to validate either
        try (OPCPackage pkg = OPCPackage.open(addSignatureRelationship("rId2", "http://invalid/sig2.xml", true))) {
            assertThat("an external signature is not validated", signatureInfo(pkg), verifiesAs(false));
        }
    }

    @Test
    void testSignatureWhichCannotBeProcessed() throws Exception {
        // a second signature part which isn't well-formed xml: SignaturePart.validate() throws for
        // it instead of returning false, so it isn't reported as valid either
        byte[] malformed = "<Signature xmlns=\"http://www.w3.org/2000/09/xmldsig#\">"
            .getBytes(StandardCharsets.UTF_8);
        try (OPCPackage pkg = OPCPackage.open(addSignaturePart("rId2", malformed))) {
            SignatureInfo si = signatureInfo(pkg);
            assertThrows(EncryptedDocumentException.class, si::verifySignature,
                "a signature which POI can't parse is not reported as valid");
        }
    }

    private static final String ORIGIN_RELS = "_xmlsignatures/_rels/origin.sigs.rels";

    @Test
    void testSignaturePartIsValidatedOnce() throws Exception {
        // three signature relationships for the one signature part
        InputStream docx = rewriteSignedDocx(entries -> {
            addSignatureRelationship(entries, ORIGIN_RELS, "rId2", "sig1.xml", false);
            addSignatureRelationship(entries, ORIGIN_RELS, "rId3", "sig1.xml", false);
        });
        try (OPCPackage pkg = OPCPackage.open(docx)) {
            SignatureInfo si = signatureInfo(pkg);
            // more than one validation would be more than one signature
            si.getSignatureConfig().setMaxSignatures(1);
            assertThat("the relationships are for one signature", si, verifiesAs(true));
        }
    }

    @Test
    void testMaxSignatures() throws Exception {
        assertEquals(SignatureConfig.DEFAULT_MAX_SIGNATURES, new SignatureConfig().getMaxSignatures());
        try (OPCPackage pkg = OPCPackage.open(addSecondSignature("rId2", false))) {
            SignatureInfo si = signatureInfo(pkg);
            si.getSignatureConfig().setMaxSignatures(2);
            assertThat(si, verifiesAs(true));
            si.getSignatureConfig().setMaxSignatures(1);
            EncryptedDocumentException e = assertThrows(EncryptedDocumentException.class, si::verifySignature);
            assertThat(e.getMessage(), containsString("setMaxSignatures"));
        }
        // also when one of the signatures is invalid, wherever it is listed
        for (String id : new String[]{"rId0", "rId2"}) {
            try (OPCPackage pkg = OPCPackage.open(addSecondSignature(id, true))) {
                SignatureInfo si = signatureInfo(pkg);
                si.getSignatureConfig().setMaxSignatures(1);
                assertThrows(EncryptedDocumentException.class, si::verifySignature);
            }
        }
    }

    @Test
    void testInvalidAndUnreadableSignatureInAnyOrder() throws Exception {
        byte[] malformed = "<Signature xmlns=\"http://www.w3.org/2000/09/xmldsig#\">"
            .getBytes(StandardCharsets.UTF_8);
        for (String[] ids : new String[][]{{"rId0", "rId2"}, {"rId2", "rId0"}, {"rId2", "rId3"}, {"rId3", "rId2"}}) {
            InputStream docx = rewriteSignedDocx(entries -> {
                putSignaturePart(entries, "sig2.xml", corruptFirstDigest(entries.get("_xmlsignatures/sig1.xml")));
                addSignatureRelationship(entries, ORIGIN_RELS, ids[0], "sig2.xml", false);
                putSignaturePart(entries, "sig3.xml", malformed);
                addSignatureRelationship(entries, ORIGIN_RELS, ids[1], "sig3.xml", false);
            });
            try (OPCPackage pkg = OPCPackage.open(docx)) {
                assertThat("an invalid signature is reported wherever it is listed: " + Arrays.toString(ids),
                    signatureInfo(pkg), verifiesAs(false));
            }
        }
    }

    @Test
    void testHasUnresolvedSignatures() throws Exception {
        try (OPCPackage pkg = OPCPackage.open(testdata.getFile("hello-world-signed.docx"), PackageAccess.READ)) {
            assertThat(signatureInfo(pkg), hasUnresolved(false));
        }
        try (OPCPackage pkg = OPCPackage.open(addSecondSignature("rId2", true))) {
            assertThat("an invalid signature is resolved", signatureInfo(pkg), hasUnresolved(false));
        }
        // the signature parts alone don't show that a signature is missing
        try (OPCPackage pkg = OPCPackage.open(addSignatureRelationship("rId2", "sig2.xml", false))) {
            assertEquals(List.of(true), partResults(pkg));
            assertThat(signatureInfo(pkg), hasUnresolved(true));
        }
        try (OPCPackage pkg = OPCPackage.open(addSignatureRelationship("rId2", "http://invalid/sig2.xml", true))) {
            assertThat(signatureInfo(pkg), hasUnresolved(true));
        }
        // a signature origin without a part
        InputStream docx = rewriteSignedDocx(entries ->
            entries.put("_rels/.rels", replace(entries.get("_rels/.rels"), "</Relationships>",
                "<Relationship Id=\"rId5\" Type=\"" + PackageRelationshipTypes.DIGITAL_SIGNATURE_ORIGIN +
                "\" Target=\"_xmlsignatures/origin2.sigs\"/></Relationships>")));
        try (OPCPackage pkg = OPCPackage.open(docx)) {
            assertEquals(List.of(true), partResults(pkg));
            assertThat(signatureInfo(pkg), hasUnresolved(true));
            assertThat(signatureInfo(pkg), verifiesAs(false));
        }
    }

    @Test
    void testOverriddenSignaturePartsAreTheOnesValidated() throws Exception {
        // the second signature is invalid
        try (OPCPackage pkg = OPCPackage.open(addSecondSignature("rId2", true))) {
            SignatureInfo first = new SignatureInfo() {
                @Override
                public Iterable<SignaturePart> getSignatureParts() {
                    return List.of(super.getSignatureParts().iterator().next());
                }
            };
            first.setOpcPackage(pkg);
            first.setSignatureConfig(new SignatureConfig());
            assertThat("only the first signature is to be validated", first, verifiesAs(true));

            SignatureInfo none = new SignatureInfo() {
                @Override
                public Iterable<SignaturePart> getSignatureParts() {
                    return List.of();
                }
            };
            none.setOpcPackage(pkg);
            none.setSignatureConfig(new SignatureConfig());
            assertThat("there has to be a signature", none, verifiesAs(false));
        }
    }

    @Test
    void testSignatureOriginWithFragment() throws Exception {
        InputStream docx = rewriteSignedDocx(entries -> {
            byte[] rels = replace(entries.get("_rels/.rels"),
                "Target=\"_xmlsignatures/origin.sigs\"", "Target=\"_xmlsignatures/origin.sigs#x\"");
            assertThat(entries.get("_rels/.rels"), is(not(rels)));
            entries.put("_rels/.rels", rels);
        });
        try (OPCPackage pkg = OPCPackage.open(docx)) {
            assertEquals(List.of(true), partResults(pkg));
            assertThat(signatureInfo(pkg), hasUnresolved(false));
            assertThat("a fragment doesn't change the part", signatureInfo(pkg), verifiesAs(true));
        }
    }

    @Test
    void testConfigIsUpdatedFromFirstSignature() throws Exception {
        File tpl = copy(testdata.getFile("hello-world-unsigned.xlsx"));
        try (OPCPackage pkg = OPCPackage.open(tpl)) {
            signPkg63011(pkg, "bug63011_key1.pem", true);
            signPkg63011(pkg, "bug63011_key2.pem", true);
        }
        try (OPCPackage pkg = OPCPackage.open(tpl, PackageAccess.READ)) {
            SignatureInfo si = signatureInfo(pkg);
            List<String> signers = new ArrayList<>();
            for (SignaturePart sp : si.getSignatureParts()) {
                assertThat("validate() of " + sp.getPackagePart().getPartName(), sp.validate(), is(true));
                signers.add(sp.getSigner().getSubjectX500Principal().getName());
            }
            assertThat(signers, hasSize(2));
            assertNotEquals(signers.get(0), signers.get(1));

            si = signatureInfo(pkg);
            SignatureConfig config = si.getSignatureConfig();
            config.setUpdateConfigOnValidate(true);
            assertThat(si, verifiesAs(true));
            assertThat("the setting is as it was", config, hasProperty("updateConfigOnValidate", is(true)));
            assertEquals(signers.get(0),
                config.getSigningCertificateChain().get(0).getSubjectX500Principal().getName(),
                "the config describes the first signature, as it did when only that one was validated");
            pkg.revert();
        }
    }

    @Test
    void testSigningReplacesEverySignature() throws Exception {
        List<InputStream> docxs = new ArrayList<>();
        // a stale signature below a second signature origin
        docxs.add(addSecondSignatureOrigin());
        // a stale signature which isn't called sigN.xml
        docxs.add(rewriteSignedDocx(entries -> {
            putSignaturePart(entries, "signature-a.xml", corruptFirstDigest(entries.get("_xmlsignatures/sig1.xml")));
            addSignatureRelationship(entries, ORIGIN_RELS, "rId2", "signature-a.xml", false);
        }));
        // signatures without a part, in and outside of the package
        docxs.add(addSignatureRelationship("rId0", "sig2.xml", false));
        docxs.add(addSignatureRelationship("rId2", "http://invalid/sig2.xml", true));
        // a signature origin without a part
        docxs.add(rewriteSignedDocx(entries ->
            entries.put("_rels/.rels", replace(entries.get("_rels/.rels"), "</Relationships>",
                "<Relationship Id=\"rId5\" Type=\"" + PackageRelationshipTypes.DIGITAL_SIGNATURE_ORIGIN +
                "\" Target=\"_xmlsignatures/origin2.sigs\"/></Relationships>"))));

        for (InputStream docx : docxs) {
            UnsynchronizedByteArrayOutputStream bos = UnsynchronizedByteArrayOutputStream.builder().get();
            try (OPCPackage pkg = OPCPackage.open(docx)) {
                assertThat(signatureInfo(pkg), verifiesAs(false));

                // allowMultipleSignatures is false by default
                SignatureInfo si = new SignatureInfo();
                si.setOpcPackage(pkg);
                si.setSignatureConfig(prepareConfig(null));
                si.confirmSignature();

                assertEquals(List.of(true), partResults(pkg), "the new signature is the only one");
                assertThat("a package which was just signed is valid", signatureInfo(pkg), verifiesAs(true));
                pkg.save(bos);
            }
            // and when it is read again
            try (OPCPackage pkg = OPCPackage.open(bos.toInputStream())) {
                assertEquals(List.of(true), partResults(pkg));
                assertThat(signatureInfo(pkg), verifiesAs(true));
            }
        }
    }

    private static SignatureInfo signatureInfo(OPCPackage pkg) {
        SignatureInfo si = new SignatureInfo();
        si.setOpcPackage(pkg);
        si.setSignatureConfig(new SignatureConfig());
        return si;
    }

    /**
     * @return the result of {@link SignaturePart#validate()} for every signature part of {@code pkg},
     *          in the order {@link SignatureInfo#getSignatureParts()} returns them
     */
    private static List<Boolean> partResults(OPCPackage pkg) {
        List<Boolean> results = new ArrayList<>();
        for (SignaturePart sp : signatureInfo(pkg).getSignatureParts()) {
            results.add(sp.validate());
        }
        return results;
    }

    /**
     * Copies hello-world-signed.docx, adding _xmlsignatures/sig2.xml as a further signature of the
     * document, which is a copy of sig1.xml, with its first reference digest changed if
     * {@code corrupt} is set, under the signature relationship id {@code id}
     */
    private static InputStream addSecondSignature(String id, boolean corrupt) throws IOException {
        return rewriteSignedDocx(entries -> {
            byte[] signature = entries.get("_xmlsignatures/sig1.xml");
            assertNotNull(signature);
            putSignaturePart(entries, corrupt ? corruptFirstDigest(signature) : signature);
            addSignatureRelationship(entries, "_xmlsignatures/_rels/origin.sigs.rels", id, "sig2.xml", false);
        });
    }

    /**
     * Copies hello-world-signed.docx, adding _xmlsignatures/origin2.sigs as a second signature
     * origin of the document, whose only signature is a copy of sig1.xml with its first reference
     * digest changed
     */
    private static InputStream addSecondSignatureOrigin() throws IOException {
        return rewriteSignedDocx(entries -> {
            byte[] signature = entries.get("_xmlsignatures/sig1.xml");
            assertNotNull(signature);
            putSignaturePart(entries, corruptFirstDigest(signature));
            // the sigs extension already has a default content type
            entries.put("_xmlsignatures/origin2.sigs", new byte[0]);
            entries.put("_xmlsignatures/_rels/origin2.sigs.rels",
                ("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Relationships xmlns=\"" +
                "http://schemas.openxmlformats.org/package/2006/relationships\"></Relationships>")
                .getBytes(StandardCharsets.UTF_8));
            addSignatureRelationship(entries, "_xmlsignatures/_rels/origin2.sigs.rels", "rId1", "sig2.xml", false);
            entries.put("_rels/.rels", replace(entries.get("_rels/.rels"), "</Relationships>",
                "<Relationship Id=\"rId5\" Type=\"" + PackageRelationshipTypes.DIGITAL_SIGNATURE_ORIGIN +
                "\" Target=\"_xmlsignatures/origin2.sigs\"/></Relationships>"));
        });
    }

    /**
     * Copies hello-world-signed.docx, adding _xmlsignatures/sig2.xml with the given content as a
     * further signature of the document, under the signature relationship id {@code id}
     */
    private static InputStream addSignaturePart(String id, byte[] content) throws IOException {
        return rewriteSignedDocx(entries -> {
            putSignaturePart(entries, content);
            addSignatureRelationship(entries, "_xmlsignatures/_rels/origin.sigs.rels", id, "sig2.xml", false);
        });
    }

    /**
     * Copies hello-world-signed.docx, registering a further signature of the document under the
     * relationship id {@code id} without adding a part for {@code target}
     */
    private static InputStream addSignatureRelationship(String id, String target, boolean external) throws IOException {
        return rewriteSignedDocx(entries ->
            addSignatureRelationship(entries, "_xmlsignatures/_rels/origin.sigs.rels", id, target, external));
    }

    private static void putSignaturePart(Map<String, byte[]> entries, byte[] content) {
        putSignaturePart(entries, "sig2.xml", content);
    }

    private static void putSignaturePart(Map<String, byte[]> entries, String name, byte[] content) {
        entries.put("_xmlsignatures/" + name, content);
        entries.put("[Content_Types].xml", replace(entries.get("[Content_Types].xml"), "</Types>",
            "<Override PartName=\"/_xmlsignatures/" + name + "\" ContentType=\"" +
            "application/vnd.openxmlformats-package.digital-signature-xmlsignature+xml\"/></Types>"));
    }

    private static void addSignatureRelationship(Map<String, byte[]> entries, String relsPart, String id,
                                                 String target, boolean external) {
        entries.put(relsPart, replace(entries.get(relsPart), "</Relationships>",
            "<Relationship Id=\"" + id + "\" Type=\"" + PackageRelationshipTypes.DIGITAL_SIGNATURE +
            "\" Target=\"" + target + "\"" + (external ? " TargetMode=\"External\"" : "") +
            "/></Relationships>"));
    }

    /**
     * @return {@code signature} with the first ds:DigestValue, i.e. the one in its ds:SignedInfo,
     *          replaced by a digest which is still well-formed but doesn't match
     */
    private static byte[] corruptFirstDigest(byte[] signature) {
        UnsynchronizedByteArrayOutputStream bos = UnsynchronizedByteArrayOutputStream.builder().get();
        try (InputStream is = UnsynchronizedByteArrayInputStream.builder().setByteArray(signature).get()) {
            Document doc = DocumentHelper.readDocument(is);
            Element digest = (Element)doc
                .getElementsByTagNameNS(SignatureFacet.XML_DIGSIG_NS, "DigestValue").item(0);
            assertNotNull(digest);
            String value = digest.getTextContent().trim();
            digest.setTextContent((value.startsWith("A") ? "B" : "A") + value.substring(1));
            XMLHelper.newTransformer().transform(new DOMSource(doc), new StreamResult(bos));
        } catch (IOException | SAXException | TransformerException e) {
            fail(e);
        }
        return bos.toByteArray();
    }

    /**
     * Copies hello-world-signed.docx, letting {@code modifier} change the ds:Signature of
     * _xmlsignatures/sig1.xml and, if {@code tamperDocument} is set, making word/document.xml
     * say "Tampered" instead of "Hello world"
     */
    private static InputStream rewriteSignature(boolean tamperDocument, Consumer<Element> modifier) throws IOException {
        return rewriteSignedDocx(entries -> {
            byte[] signature = entries.get("_xmlsignatures/sig1.xml");
            assertNotNull(signature);
            UnsynchronizedByteArrayOutputStream bos = UnsynchronizedByteArrayOutputStream.builder().get();
            try (InputStream is = UnsynchronizedByteArrayInputStream.builder().setByteArray(signature).get()) {
                Document doc = DocumentHelper.readDocument(is);
                modifier.accept(doc.getDocumentElement());
                XMLHelper.newTransformer().transform(new DOMSource(doc), new StreamResult(bos));
            } catch (IOException | SAXException | TransformerException e) {
                fail(e);
            }
            entries.put("_xmlsignatures/sig1.xml", bos.toByteArray());
            if (tamperDocument) {
                entries.put("word/document.xml", replace(entries.get("word/document.xml"), "Hello world", "Tampered"));
            }
        });
    }

    /**
     * @return the ds:Object of {@code signature} with the given Id
     */
    private static Element signedObject(Element signature, String id) {
        NodeList objects = signature.getElementsByTagNameNS(SignatureFacet.XML_DIGSIG_NS, "Object");
        for (int i=0; i<objects.getLength(); i++) {
            Element obj = (Element)objects.item(i);
            if (id.equals(obj.getAttribute("Id"))) {
                return obj;
            }
        }
        return fail("no ds:Object with the Id " + id);
    }

    /**
     * Moves {@code el} into a new ds:Object which takes its place, which leaves the canonical form
     * of {@code el} and so its digest unchanged
     */
    private static void wrapInObject(Element el) {
        String prefix = el.getPrefix();
        Element wrapper = el.getOwnerDocument().createElementNS(SignatureFacet.XML_DIGSIG_NS,
            prefix == null ? "Object" : prefix + ":Object");
        el.getParentNode().replaceChild(wrapper, el);
        wrapper.appendChild(el);
    }

    /**
     * Validates the XML signature of the first signature part on its own, i.e. the SignedInfo
     * digests, the manifests and the signature value, without the structural checks which
     * {@link SignaturePart#validate()} adds
     */
    private static boolean validateXmlSignature(SignatureInfo si) throws Exception {
        SignaturePart sp = si.getSignatureParts().iterator().next();
        Document doc;
        try (InputStream is = sp.getPackagePart().getInputStream()) {
            doc = DocumentHelper.readDocument(is);
        }
        NodeList nl = (NodeList)XPathHelper.getFactory().newXPath()
            .compile("//*[@Id]").evaluate(doc, XPathConstants.NODESET);
        for (int i=0; i<nl.getLength(); i++) {
            ((Element)nl.item(i)).setIdAttribute("Id", true);
        }

        DOMValidateContext ctx = new DOMValidateContext(new KeyInfoKeySelector(), doc);
        ctx.setProperty("org.jcp.xml.dsig.validateManifests", Boolean.TRUE);
        ctx.setProperty("org.apache.jcp.xml.dsig.secureValidation", si.getSignatureConfig().isSecureValidation());
        ctx.setURIDereferencer(si.getUriDereferencer());
        return si.getSignatureFactory().unmarshalXMLSignature(ctx).validate(ctx);
    }

    /**
     * Copies hello-world-signed.docx, adding {@code rel} to _rels/.rels and, if {@code addTamperedPart}
     * is set, a word/tampered.xml main part which says "Tampered" instead of "Hello world"
     */
    private static InputStream modifySignedDocx(String rel, boolean addTamperedPart) throws IOException {
        return rewriteSignedDocx(entries -> {
            entries.put("_rels/.rels", replace(entries.get("_rels/.rels"), "</Relationships>", rel + "</Relationships>"));
            if (addTamperedPart) {
                entries.put("[Content_Types].xml", replace(entries.get("[Content_Types].xml"), "</Types>",
                    "<Override PartName=\"/word/tampered.xml\" ContentType=\"" +
                    XWPFRelation.DOCUMENT.getContentType() + "\"/></Types>"));
                byte[] document = entries.get("word/document.xml");
                assertNotNull(document);
                entries.put("word/tampered.xml", replace(document, "Hello world", "Tampered"));
            }
        });
    }

    /**
     * Copies hello-world-signed.docx, letting {@code modifier} change, add or remove entries by name
     */
    private static InputStream rewriteSignedDocx(Consumer<Map<String, byte[]>> modifier) throws IOException {
        return rewriteDocx(testdata.getFile("hello-world-signed.docx"), modifier);
    }

    /**
     * Copies {@code file}, letting {@code modifier} change, add or remove entries by name
     */
    private static InputStream rewriteDocx(File file, Consumer<Map<String, byte[]>> modifier) throws IOException {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        try (ZipFile zf = ZipFile.builder().setFile(file).get()) {
            for (ZipArchiveEntry ze : Collections.list(zf.getEntries())) {
                try (InputStream is = zf.getInputStream(ze)) {
                    entries.put(ze.getName(), IOUtils.toByteArray(is));
                }
            }
        }
        modifier.accept(entries);

        UnsynchronizedByteArrayOutputStream bos = UnsynchronizedByteArrayOutputStream.builder().get();
        try (ZipArchiveOutputStream zos = new ZipArchiveOutputStream(bos)) {
            for (Map.Entry<String, byte[]> me : entries.entrySet()) {
                zos.putArchiveEntry(new ZipArchiveEntry(me.getKey()));
                zos.write(me.getValue());
                zos.closeArchiveEntry();
            }
        }
        return bos.toInputStream();
    }

    private static byte[] replace(byte[] data, String target, String replacement) {
        return new String(data, StandardCharsets.UTF_8).replace(target, replacement).getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void testSignSpreadsheetWithSignatureInfo() throws Exception {
        String testFile = "hello-world-unsigned.xlsx";
        DummyKeystore ks = new DummyKeystore(STORE_PASS);
        KeyCertPair certPair = ks.createDummyKey();


        try (OPCPackage pkg = OPCPackage.open(copy(testdata.getFile(testFile)), PackageAccess.READ_WRITE)) {
            SignatureConfig sic = new SignatureConfig();
            sic.setKey(certPair.getKey());
            sic.setSigningCertificateChain(certPair.getX509Chain());
            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(sic);
            // hash > sha1 doesn't work in excel viewer ...
            si.confirmSignature();
            List<X509Certificate> result = new ArrayList<>();
            for (SignaturePart sp : si.getSignatureParts()) {
                if (sp.validate()) {
                    result.add(sp.getSigner());
                }
            }
            assertEquals(1, result.size());
        }
    }

    @Test
    void testSignEnvelopingDocument() throws Exception {
        String testFile = "hello-world-unsigned.xlsx";
        File sigCopy = testdata.getFile(testFile);
        UnsynchronizedByteArrayOutputStream bos = UnsynchronizedByteArrayOutputStream.builder().setBufferSize(50000).get();

        final String execTimestr;

        DummyKeystore ks = new DummyKeystore(STORE_PASS);
        KeyCertPair certPair = ks.createDummyKey();

        try (OPCPackage pkg = OPCPackage.open(copy(sigCopy), PackageAccess.READ_WRITE)) {

            final X509CRL crl = ks.generateCrl(certPair);

            // setup
            SignatureConfig signatureConfig = new SignatureConfig();
            signatureConfig.setKey(certPair.getKey());

            /*
             * We need at least 2 certificates for the XAdES-C complete certificate
             * refs construction.
             */
            List<X509Certificate> certificateChain = new ArrayList<>();
            certificateChain.add(certPair.getX509());
            certificateChain.add(certPair.getX509());
            signatureConfig.setSigningCertificateChain(certificateChain);

            signatureConfig.addSignatureFacet(new OOXMLSignatureFacet());
            signatureConfig.addSignatureFacet(new EnvelopedSignatureFacet());
            signatureConfig.addSignatureFacet(new KeyInfoSignatureFacet());
            signatureConfig.addSignatureFacet(new XAdESSignatureFacet());
            signatureConfig.addSignatureFacet(new XAdESXLSignatureFacet());

            // check for internet, no error means it works
            boolean mockTsp = (getAccessError("http://timestamp.comodoca.com/rfc3161", true, 10000) != null);

            // http://timestamping.edelweb.fr/service/tsp
            // http://tsa.belgium.be/connect
            // http://timestamp.comodoca.com/authenticode
            // http://timestamp.comodoca.com/rfc3161
            // http://services.globaltrustfinder.com/adss/tsa
            signatureConfig.setTspUrl("http://timestamp.comodoca.com/rfc3161");
            signatureConfig.setTspRequestPolicy(null); // comodoca request fails, if default policy is set ...
            signatureConfig.setTspOldProtocol(false);

            signatureConfig.setXadesDigestAlgo(HashAlgorithm.sha512);
            signatureConfig.setXadesRole("Xades Reviewer");
            signatureConfig.setSignatureDescription("test xades signature");

            execTimestr = signatureConfig.formatExecutionTime();

            //set proxy info if any
            String proxy = System.getProperty("http_proxy");
            if (StringUtil.isNotBlank(proxy)) {
                signatureConfig.setProxyUrl(proxy);
            }

            if (mockTsp) {
                TimeStampService tspService = (signatureInfo, data, revocationData) -> {
                    revocationData.addCRL(crl);
                    return "time-stamp-token".getBytes(LocaleUtil.CHARSET_1252);
                };
                signatureConfig.setTspService(tspService);
            } else {
                TimeStampServiceValidator tspValidator = (validateChain, revocationData) -> {
                    for (X509Certificate certificate : validateChain) {
                        LOG.atDebug().log("certificate: {}", certificate.getSubjectX500Principal());
                        LOG.atDebug().log("validity: {} - {}", certificate.getNotBefore(), certificate.getNotAfter());
                    }
                };
                signatureConfig.setTspValidator(tspValidator);
                signatureConfig.setTspOldProtocol(signatureConfig.getTspUrl().contains("edelweb"));
            }

            final RevocationData revocationData = new RevocationData();
            revocationData.addCRL(crl);
            Calendar cal = LocaleUtil.getLocaleCalendar(LocaleUtil.TIMEZONE_UTC);
            OCSPResp ocspResp = ks.createOcspResp(certPair, cal.getTimeInMillis());
            revocationData.addOCSP(ocspResp.getEncoded());

            RevocationDataService revocationDataService = revocationChain -> revocationData;
            signatureConfig.setRevocationDataService(revocationDataService);

            // operate
            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(signatureConfig);
            try {
                si.confirmSignature();
            } catch (RuntimeException e) {
                // only allow a ConnectException because of timeout, we see this in Jenkins from time to time...
                if (e.getCause() == null) {
                    throw e;
                }
                if ((e.getCause() instanceof ConnectException) || (e.getCause() instanceof SocketTimeoutException)) {
                    assumeFalse(e.getCause().getMessage().contains("timed out"),
                        "Only allowing ConnectException with 'timed out' as message here, but had: " + e);
                } else if (e.getCause() instanceof IOException) {
                    assumeFalse(e.getCause().getMessage().contains("Error contacting TSP server"),
                        "Only allowing IOException with 'Error contacting TSP server' as message here, but had: " + e);
                } else if (e.getCause() instanceof RuntimeException) {
                    assumeFalse(e.getCause().getMessage().contains("This site is cur"),
                        "Only allowing RuntimeException with 'This site is cur' as message here, but had: " + e);
                }
                throw e;
            }

            // verify
            Iterator<SignaturePart> spIter = si.getSignatureParts().iterator();
            assertTrue(spIter.hasNext(), "Had: " + pkg.getRelationshipsByType(PackageRelationshipTypes.DIGITAL_SIGNATURE_ORIGIN));
            SignaturePart sp = spIter.next();
            boolean valid = sp.validate();
            assertTrue(valid);

            SignatureDocument sigDoc = sp.getSignatureDocument();
            String declareNS =
                    "declare namespace xades='http://uri.etsi.org/01903/v1.3.2#'; "
                            + "declare namespace ds='http://www.w3.org/2000/09/xmldsig#'; ";

            String digestValXQuery = declareNS +
                    "$this/ds:Signature/ds:SignedInfo/ds:Reference";
            for (ReferenceType rt : (ReferenceType[]) sigDoc.selectPath(digestValXQuery)) {
                assertNotNull(rt.getDigestValue());
                assertEquals(signatureConfig.getDigestMethodUri(), rt.getDigestMethod().getAlgorithm());
            }

            String certDigestXQuery = declareNS +
                    "$this//xades:SigningCertificate/xades:Cert/xades:CertDigest";
            XmlObject[] xoList = sigDoc.selectPath(certDigestXQuery);
            assertEquals(1, xoList.length);
            DigestAlgAndValueType certDigest = (DigestAlgAndValueType) xoList[0];
            assertNotNull(certDigest.getDigestValue());

            String qualPropXQuery = declareNS +
                    "$this/ds:Signature/ds:Object/xades:QualifyingProperties";
            xoList = sigDoc.selectPath(qualPropXQuery);
            assertEquals(1, xoList.length);
            QualifyingPropertiesType qualProp = (QualifyingPropertiesType) xoList[0];
            boolean qualPropXsdOk = qualProp.validate();
            assertTrue(qualPropXsdOk);

            pkg.save(bos);
        }

        try (OPCPackage pkg = OPCPackage.open(bos.toInputStream())) {
            SignatureConfig signatureConfig = new SignatureConfig();
            signatureConfig.setUpdateConfigOnValidate(true);

            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(signatureConfig);

            assertTrue(si.verifySignature());

            assertEquals(HashAlgorithm.sha512, signatureConfig.getXadesDigestAlgo());
            assertEquals("Xades Reviewer", signatureConfig.getXadesRole());
            assertEquals("test xades signature", signatureConfig.getSignatureDescription());
            assertEquals(execTimestr, signatureConfig.formatExecutionTime());
        }
    }

    public static String getAccessError(String destinationUrl, boolean fireRequest, int timeout) {
        URL url;
        try {
            url = new URI(destinationUrl).toURL();
        } catch (MalformedURLException | URISyntaxException e) {
            throw new IllegalArgumentException("Invalid destination URL", e);
        }

        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) url.openConnection();

            // set specified timeout if non-zero
            if(timeout != 0) {
                conn.setConnectTimeout(timeout);
                conn.setReadTimeout(timeout);
            }

            conn.setDoOutput(false);
            conn.setDoInput(true);

            /* if connecting is not possible this will throw a connection refused exception */
            conn.connect();

            if (fireRequest) {
                conn.getInputStream().close();
            }
            /* if connecting is possible we return true here */
            return null;

        } catch (IOException e) {
            /* exception is thrown -> server not available */
            return e.getClass().getName() + ": " + e.getMessage();
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    @Test
    void testCertChain() throws Exception {
        DummyKeystore ks = new DummyKeystore(testdata.getFile("chaintest.pfx"), STORE_PASS);
        KeyCertPair certPair = ks.getKeyPair("poitest", "test");

        String testFile = "hello-world-unsigned.xlsx";
        try (OPCPackage pkg = OPCPackage.open(copy(testdata.getFile(testFile)), PackageAccess.READ_WRITE)) {

            SignatureConfig signatureConfig = new SignatureConfig();
            signatureConfig.setKey(certPair.getKey());
            signatureConfig.setSigningCertificateChain(certPair.getX509Chain());
            Calendar oldCal = LocaleUtil.getLocaleCalendar(2007, 7, 1);
            signatureConfig.setExecutionTime(oldCal.getTime());
            signatureConfig.setDigestAlgo(HashAlgorithm.sha1);

            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(signatureConfig);

            si.confirmSignature();

            for (SignaturePart sp : si.getSignatureParts()) {
                assertTrue(sp.validate(), "Could not validate");
                X509Certificate signer = sp.getSigner();
                assertNotNull(signer, "signer undefined?!");
                List<X509Certificate> certChainRes = sp.getCertChain();
                assertEquals(3, certChainRes.size());
            }

        }
    }

    @Test
    void testNonSha1() throws Exception {
        String testFile = "hello-world-unsigned.xlsx";
        DummyKeystore ks = new DummyKeystore(STORE_PASS);
        KeyCertPair certPair = ks.createDummyKey();

        SignatureConfig signatureConfig = new SignatureConfig();
        signatureConfig.setKey(certPair.getKey());
        signatureConfig.setSigningCertificateChain(certPair.getX509Chain());

        HashAlgorithm[] testAlgo = {HashAlgorithm.sha224, HashAlgorithm.sha256
                , HashAlgorithm.sha384, HashAlgorithm.sha512, HashAlgorithm.ripemd160};

        for (HashAlgorithm ha : testAlgo) {
            signatureConfig.setDigestAlgo(ha);
            try (OPCPackage pkg = OPCPackage.open(copy(testdata.getFile(testFile)), PackageAccess.READ_WRITE)) {
                SignatureInfo si = new SignatureInfo();
                si.setOpcPackage(pkg);
                si.setSignatureConfig(signatureConfig);

                si.confirmSignature();
                boolean b = si.verifySignature();
                assertTrue(b, "Signature not correctly calculated for " + ha);
            } catch (EncryptedDocumentException e) {
                assumeTrue(e.getMessage().startsWith("Export Restrictions"));
            }
        }
    }

    // Test signing of external references / hyperlinks
    @Test
    void bug65214() throws Exception {
        DummyKeystore ks = new DummyKeystore(STORE_PASS);
        KeyCertPair certPair = ks.createDummyKey();

        UnsynchronizedByteArrayOutputStream bos = UnsynchronizedByteArrayOutputStream.builder().get();
        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFHyperlinkRun r = doc.createParagraph().createHyperlinkRun("http://poi.apache.org");
            r.setText("Hyperlink");
            r.setUnderline(UnderlinePatterns.SINGLE);
            r.setUnderlineColor("0000FF");
            doc.write(bos);
        }

        SignatureConfig signatureConfig = new SignatureConfig();
        signatureConfig.setKey(certPair.getKey());
        signatureConfig.setSigningCertificateChain(certPair.getX509Chain());
        signatureConfig.setDigestAlgo(HashAlgorithm.sha256);
        try (OPCPackage pkg = OPCPackage.open(bos.toInputStream())) {
            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(signatureConfig);
            si.confirmSignature();
            bos.reset();
            pkg.save(bos);
        } catch (EncryptedDocumentException e) {
            assumeTrue(e.getMessage().startsWith("Export Restrictions"));
        }

        try (OPCPackage pkg = OPCPackage.open(bos.toInputStream())) {
            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(signatureConfig);
            si.verifySignature();
        } catch (EncryptedDocumentException e) {
            assumeTrue(e.getMessage().startsWith("Export Restrictions"));
        }
    }

    @Test
    void bug58630() throws Exception {
        DummyKeystore ks = new DummyKeystore(STORE_PASS);
        KeyCertPair certPair = ks.createDummyKey();

        // test deletion of sheet 0 and signing
        File tpl = copy(testdata.getFile("bug58630.xlsx"));
        try (SXSSFWorkbook wb1 = new SXSSFWorkbook((XSSFWorkbook)WorkbookFactory.create(tpl), 10)) {
            wb1.setCompressTempFiles(true);
            wb1.removeSheetAt(0);
            UnsynchronizedByteArrayOutputStream os = UnsynchronizedByteArrayOutputStream.builder().get();
            wb1.write(os);

            try (OPCPackage pkg = OPCPackage.open(os.toInputStream())) {
                SignatureConfig signatureConfig = new SignatureConfig();
                signatureConfig.setKey(certPair.getKey());
                signatureConfig.setSigningCertificateChain(certPair.getX509Chain());

                SignatureInfo si = new SignatureInfo();
                si.setOpcPackage(pkg);
                si.setSignatureConfig(signatureConfig);
                si.confirmSignature();
                assertTrue(si.verifySignature(), "invalid signature");
            }
        }
    }

    @Test
    void testMultiSign() throws Exception {
        Calendar cal = LocaleUtil.getLocaleCalendar(LocaleUtil.TIMEZONE_UTC);
        cal.clear();
        cal.setTimeZone(LocaleUtil.TIMEZONE_UTC);
        cal.set(2018, Calendar.DECEMBER, 14);

        // test signing with separate opened packages
        File tpl = copy(testdata.getFile("hello-world-unsigned.xlsx"));
        try (OPCPackage pkg = OPCPackage.open(tpl)) {
            signPkg63011(pkg, "bug63011_key1.pem", true);
        }

        try (OPCPackage pkg = OPCPackage.open(tpl)) {
            signPkg63011(pkg, "bug63011_key2.pem", true);
        }

        verifyPkg63011(tpl, true);

        // test signing with single opened package
        tpl = copy(testdata.getFile("hello-world-unsigned.xlsx"));
        try (OPCPackage pkg = OPCPackage.open(tpl)) {
            signPkg63011(pkg, "bug63011_key1.pem", true);
            signPkg63011(pkg, "bug63011_key2.pem", true);
        }

        verifyPkg63011(tpl, true);

        try (OPCPackage pkg = OPCPackage.open(tpl)) {
            signPkg63011(pkg, "bug63011_key1.pem", true);
            signPkg63011(pkg, "bug63011_key2.pem", false);
        }

        verifyPkg63011(tpl, false);
    }

    private void verifyPkg63011(File tpl, boolean multi) throws InvalidFormatException, IOException {
        try (OPCPackage pkg = OPCPackage.open(tpl, PackageAccess.READ)) {
            SignatureConfig sic = new SignatureConfig();
            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(sic);
            List<X509Certificate> result = new ArrayList<>();
            for (SignaturePart sp : si.getSignatureParts()) {
                if (sp.validate()) {
                    result.add(sp.getSigner());
                }
            }

            assertNotNull(result);

            String[] act = result.stream().map(X509Certificate::getSubjectX500Principal).map(X500Principal::getName).toArray(String[]::new);
            String[] exp = multi ? new String[]{ "CN=Muj Klic", "CN=My Second key" } : new String[]{ "CN=My Second key" };
            assertArrayEquals(exp, act);

            assertTrue(si.verifySignature());
            pkg.revert();
        }
    }

    private void signPkg63011(OPCPackage pkg, String pemFile, boolean multi)
        throws IOException, GeneralSecurityException, XMLSignatureException, MarshalException {
        assertNotNull(pkg);

        DummyKeystore ks = new DummyKeystore("test");
        final KeyCertPair certPair;
        try {
            certPair = ks.addEntryFromPEM(testdata.getFile(pemFile), "test");
        } catch (KeyStoreException e) {
            // some JDKs do not have the proper setup, let's avoid strange test-failures due to this
            assumeTrue(e.getMessage().startsWith("unrecognized algorithm name: PBEWithSHA1AndDESede"));
            throw e;
        }

        SignatureConfig config = new SignatureConfig();
        config.setKey(certPair.getKey());
        config.setSigningCertificateChain(certPair.getX509Chain());
        Calendar cal = LocaleUtil.getLocaleCalendar(LocaleUtil.TIMEZONE_UTC);
        config.setExecutionTime(cal.getTime());
        config.setAllowMultipleSignatures(multi);

        SignatureInfo si = new SignatureInfo();
        si.setOpcPackage(pkg);
        si.setSignatureConfig(config);
        si.confirmSignature();
    }

    @Test
    void testRetrieveCertificate() throws InvalidFormatException, IOException {
        SignatureConfig sic = new SignatureConfig();
        // starting with xmlsec 2.3.0 disabling secure validation was necessary because of limitations
        // on the amount of processed internal references (max. 30)
        sic.setSecureValidation(false);

        final File file = testdata.getFile("PPT2016withComment.pptx");
        try (final OPCPackage pkg = OPCPackage.open(file, PackageAccess.READ)) {
            sic.setUpdateConfigOnValidate(true);
            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(sic);
            assertTrue(si.verifySignature());
        }

        final List<X509Certificate> certs = sic.getSigningCertificateChain();
        assertEquals(1, certs.size());
        assertEquals("CN=Test", certs.get(0).getSubjectX500Principal().getName());
        assertEquals("SuperDuper-Reviewer", sic.getXadesRole());
        assertEquals("Purpose for signing", sic.getSignatureDescription());
        assertEquals("2018-06-10T09:00:54Z", sic.formatExecutionTime());
        assertEquals(CanonicalizationMethod.INCLUSIVE, sic.getCanonicalizationMethod());
    }

    private interface XmlDocumentPackageInit {
        POIXMLDocument init(SignatureLine line, OPCPackage pkg) throws IOException, XmlException;
    }

    @Test
    void createXAdES_T_65623() throws Exception {
        DummyKeystore ks = new DummyKeystore(STORE_PASS);
        final KeyCertPair certPair;
        try {
            certPair = ks.createDummyKey();
        } catch (KeyStoreException e) {
            // some JDKs do not have the proper setup, let's avoid strange test-failures due to this
            assumeTrue(e.getMessage().startsWith("unrecognized algorithm name: PBEWithSHA1AndDESede"));
            throw e;
        }

        UnsynchronizedByteArrayOutputStream bos = UnsynchronizedByteArrayOutputStream.builder().get();
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            wb.createSheet().createRow(0).createCell(0).setCellValue("Test");
            wb.write(bos);
        }

        SignatureConfig signatureConfig = new SignatureConfig();
        signatureConfig.setDigestAlgo(HashAlgorithm.sha256);
        signatureConfig.setKey(certPair.getKey());
        signatureConfig.setSigningCertificateChain(certPair.getX509Chain());

        // mock tsp
        // signatureConfig.setTspUrl("http://timestamp.digicert.com");
        final X509CRL crl = ks.generateCrl(certPair);
        TimeStampService tspService = (signatureInfo, data, revocationData) -> {
            revocationData.addCRL(crl);
            return "time-stamp-token".getBytes(LocaleUtil.CHARSET_1252);
        };
        signatureConfig.setTspService(tspService);

        signatureConfig.setTspRequestPolicy(null); // comodoca request fails, if default policy is set ...
        signatureConfig.setTspOldProtocol(false);

        signatureConfig.setXadesDigestAlgo(HashAlgorithm.sha512);
        signatureConfig.setXadesRole("Xades Reviewer");
        signatureConfig.setSignatureDescription("test xades signature");

        signatureConfig.setSignatureFacets(Arrays.asList(
            new OOXMLSignatureFacet(),
            new KeyInfoSignatureFacet(),
            new XAdESSignatureFacet(),
            new Office2010SignatureFacet(),
            new XAdESXLSignatureFacet()
        ));

        // create signature
        try (OPCPackage pkg = OPCPackage.open(bos.toInputStream())) {
            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(signatureConfig);
            si.confirmSignature();

            bos.reset();
            pkg.save(bos);
        } catch (EncryptedDocumentException e) {
            assumeTrue(e.getMessage().startsWith("Export Restrictions"));
        }

        // check if timestamp node is filled
        try (OPCPackage pkg = OPCPackage.open(bos.toInputStream())) {
            SignatureInfo si = new SignatureInfo();
            si.setOpcPackage(pkg);
            si.setSignatureConfig(signatureConfig);
            assertTrue(si.verifySignature());
            boolean found = false;
            for (SignaturePart sp : si.getSignatureParts()) {
                for (ObjectType ot : sp.getSignatureDocument().getSignature().getObjectArray()) {
                    try (XmlCursor xc = ot.newCursor()) {
                        if (xc.toChild(SignatureFacet.XADES_132_NS, "QualifyingProperties")) {
                            QualifyingPropertiesType qpt = (QualifyingPropertiesType) xc.getObject();
                            assertTrue(qpt.isSetUnsignedProperties());
                            UnsignedPropertiesType up = qpt.getUnsignedProperties();
                            assertTrue(up.isSetUnsignedSignatureProperties());
                            UnsignedSignaturePropertiesType ups = up.getUnsignedSignatureProperties();
                            assertEquals(1, ups.sizeOfSignatureTimeStampArray());
                            XAdESTimeStampType ts = ups.getSignatureTimeStampArray(0);
                            assertEquals(1, ts.sizeOfEncapsulatedTimeStampArray());
                            EncapsulatedPKIDataType ets = ts.getEncapsulatedTimeStampArray(0);
                            assertFalse(ets.getStringValue().isEmpty());
                            found = true;
                        }
                    }
                }
            }
            assertTrue(found);
        }
    }


    @Test
    @Tag("scratchpad.ignore")
    void testSignatureImage() throws Exception {
        DummyKeystore ks = new DummyKeystore(STORE_PASS);
        KeyCertPair certPair = ks.createDummyKey();

        List<Supplier<SignatureLine>> lines = Arrays.asList(XSSFSignatureLine::new, XWPFSignatureLine::new);
        for (Supplier<SignatureLine> sup : lines) {
            SignatureLine line = sup.get();
            line.setSuggestedSigner("Jack Sparrow");
            line.setSuggestedSigner2("Captain");
            line.setSuggestedSignerEmail("jack.bl@ck.perl");
            line.setInvalidStamp("Bungling!");
            line.setPlainSignature(testdata.readFile("jack-sign.emf"));

            String[] ext = { "" };
            BiFunction<SignatureLine,String[],POIXMLDocument> init =
                (line instanceof XSSFSignatureLine)
                ? this::initSignatureImageXSSF
                : this::initSignatureImageXWPF;

            File signDoc;
            try (POIXMLDocument xmlDoc = init.apply(line,ext)) {
                signDoc = TempFile.createTempFile("visual-signature", ext[0]);
                try (FileOutputStream fos = new FileOutputStream(signDoc)) {
                    xmlDoc.write(fos);
                }
            }

            try (OPCPackage pkg = OPCPackage.open(signDoc, PackageAccess.READ_WRITE)) {
                SignatureConfig sic = new SignatureConfig();
                sic.setKey(certPair.getKey());
                sic.setSigningCertificateChain(certPair.getX509Chain());

                line.updateSignatureConfig(sic);

                sic.setDigestAlgo(HashAlgorithm.sha1);
                SignatureInfo si = new SignatureInfo();
                si.setOpcPackage(pkg);
                si.setSignatureConfig(sic);
                // hash > sha1 doesn't work in excel viewer ...
                si.confirmSignature();
            } catch (java.util.ServiceConfigurationError e) {
                assumeFalse(true, "running on module-path / JPMS and batik is \"kaputt\" WRT JPMS");
            }

            XmlDocumentPackageInit reinit =
                (line instanceof XSSFSignatureLine)
                ? this::initSignatureImageXSSF
                : this::initSignatureImageXWPF;

            try (OPCPackage pkg = OPCPackage.open(signDoc, PackageAccess.READ)) {
                SignatureLine line2 = sup.get();
                try (POIXMLDocument doc = reinit.init(line2, pkg)) {
                    assertNotNull(doc);

                    line2.parse();
                    assertEquals(line.getSuggestedSigner(), line2.getSuggestedSigner());
                    assertEquals(line.getSuggestedSigner2(), line2.getSuggestedSigner2());
                    assertEquals(line.getSuggestedSignerEmail(), line2.getSuggestedSignerEmail());
                }

                pkg.revert();
            }
        }
    }

    private XWPFDocument initSignatureImageXWPF(SignatureLine line, String[] ext) {
        XWPFDocument doc = new XWPFDocument();
        ((XWPFSignatureLine)line).add(doc.createParagraph());
        ext[0] = ".docx";
        return doc;
    }

    private XWPFDocument initSignatureImageXWPF(SignatureLine line, OPCPackage pkg) throws IOException, XmlException {
        XWPFDocument doc = new XWPFDocument(pkg);
        ((XWPFSignatureLine)line).parse(doc);
        return doc;
    }

    private XSSFWorkbook initSignatureImageXSSF(SignatureLine line, String[] ext) {
        XSSFWorkbook xls = new XSSFWorkbook();
        XSSFSheet sheet = xls.createSheet();
        XSSFClientAnchor anchor = new XSSFClientAnchor(0,0,0,0,3,3,8,13);
        ((XSSFSignatureLine)line).add(sheet, anchor);
        ext[0] = ".xlsx";
        return xls;
    }

    private XSSFWorkbook initSignatureImageXSSF(SignatureLine line, OPCPackage pkg) throws IOException, XmlException {
        XSSFWorkbook xls = new XSSFWorkbook(pkg);
        ((XSSFSignatureLine)line).parse(xls.getSheetAt(0));
        return xls;
    }

    @Test
    void commitmentType65672() throws Exception {
        DummyKeystore ks = new DummyKeystore(STORE_PASS);
        final KeyCertPair certPair;
        try {
            certPair = ks.createDummyKey();
        } catch (KeyStoreException e) {
            // some JDKs do not have the proper setup, let's avoid strange test-failures due to this
            assumeTrue(e.getMessage().startsWith("unrecognized algorithm name: PBEWithSHA1AndDESede"));
            throw e;
        }

        UnsynchronizedByteArrayOutputStream bos = UnsynchronizedByteArrayOutputStream.builder().get();
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            wb.createSheet().createRow(0).createCell(0).setCellValue("test");
            wb.write(bos);
        }

        String commitType = "POI Test commit";
        try (OPCPackage pkg = OPCPackage.open(bos.toInputStream())) {
            SignatureConfig sc = new SignatureConfig();
            sc.setKey(certPair.getKey());
            sc.setSigningCertificateChain(certPair.getX509Chain());
            sc.setCommitmentType(commitType);
            SignatureInfo si = new SignatureInfo();
            si.setSignatureConfig(sc);
            si.setOpcPackage(pkg);
            si.confirmSignature();
            bos.reset();
            pkg.save(bos);
        }

        try (OPCPackage pkg = OPCPackage.open(bos.toInputStream())) {
            SignatureInfo si = new SignatureInfo();
            SignatureConfig sc = new SignatureConfig();
            sc.setUpdateConfigOnValidate(true);
            si.setSignatureConfig(sc);
            si.setOpcPackage(pkg);
            si.verifySignature();
            assertEquals(commitType, sc.getCommitmentType());
        }
    }


    private SignatureConfig prepareConfig(String pfxInput) throws Exception {
        DummyKeystore ks = (pfxInput == null) ? new DummyKeystore(STORE_PASS) : new DummyKeystore(pfxInput, STORE_PASS);
        KeyCertPair certPair = ks.createDummyKey();

        SignatureConfig signatureConfig = new SignatureConfig();
        signatureConfig.setKey(certPair.getKey());
        signatureConfig.setSigningCertificateChain(certPair.getX509Chain());

        Calendar cal = LocaleUtil.getLocaleCalendar(LocaleUtil.TIMEZONE_UTC);
        signatureConfig.setExecutionTime(cal.getTime());
        signatureConfig.setDigestAlgo(HashAlgorithm.sha1);

        return signatureConfig;
    }

    private void sign(OPCPackage pkgCopy) throws Exception {
        int signerCount = 1;

        SignatureConfig signatureConfig = prepareConfig(null);

        SignatureInfo si = new SignatureInfo();
        si.setOpcPackage(pkgCopy);
        si.setSignatureConfig(signatureConfig);

        final Document document = DocumentHelper.createDocument();
        final DOMSignContext xmlSignContext = si.createXMLSignContext(document);

        // operate
        final DOMSignedInfo signedInfo = si.preSign(xmlSignContext);

        // verify
        assertNotNull(signedInfo);
        assertEquals("Office OpenXML Document", signatureConfig.getSignatureDescription());

        // setup: key material, signature value
        final String signatureValue = si.signDigest(xmlSignContext, signedInfo);

        // operate: postSign
        si.postSign(xmlSignContext, signatureValue);

        // verify: signature
        si.setOpcPackage(pkgCopy);
        List<X509Certificate> result = new ArrayList<>();
        for (SignaturePart sp : si.getSignatureParts()) {
            if (sp.validate()) {
                result.add(sp.getSigner());
            }
        }
        assertEquals(signerCount, result.size());
    }

    private static File copy(File input) throws IOException {
        String extension = input.getName().replaceAll(".*?(\\.[^.]+)?$", "$1");
        if (extension.isEmpty()) {
            extension = ".zip";
        }

        // ensure that we create the "build" directory as it might not be existing
        // in the Sonar Maven runs where we are at a different source directory
        File buildDir = new File("build");
        if(!buildDir.exists()) {
            assertTrue(buildDir.mkdirs(), "Failed to create " + buildDir.getAbsolutePath());
        }
        File tmpFile = new File(buildDir, "sigtest"+extension);

        try (OutputStream fos = new FileOutputStream(tmpFile)) {
            try (InputStream fis = new FileInputStream(input)) {
                IOUtils.copy(fis, fos);
            }
        }

        return tmpFile;
    }
}
