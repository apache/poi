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

import static org.apache.poi.ooxml.POIXMLTypeLoader.DEFAULT_XML_OPTIONS;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import javax.xml.namespace.QName;

import com.microsoft.schemas.office.spreadsheetml.x2018.threadedcomments.CTPerson;
import com.microsoft.schemas.office.spreadsheetml.x2018.threadedcomments.CTPersonList;
import com.microsoft.schemas.office.spreadsheetml.x2018.threadedcomments.PersonListDocument;
import org.apache.logging.log4j.Logger;
import org.apache.poi.logging.PoiLogManager;
import org.apache.poi.ooxml.POIXMLDocumentPart;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlOptions;

/**
 * The persons part of a workbook ({@code xl/persons/person.xml}): the people who wrote the
 * threaded comments of the workbook, see {@link XSSFThreadedComment#getPersonId()}.
 * <p>
 * A part that cannot be parsed is logged and left as it is: it has no persons, and saving the
 * workbook writes it back unchanged.
 *
 * @since 6.1.0
 */
public class XSSFPersons extends POIXMLDocumentPart {
    private static final Logger LOG = PoiLogManager.getLogger(XSSFPersons.class);

    private CTPersonList ctPersonList;
    private Map<String, CTPerson> persons;

    /**
     * Construct an empty part for a new workbook.
     */
    public XSSFPersons() {
        ctPersonList = CTPersonList.Factory.newInstance();
    }

    /**
     * Construct the part from a package part
     *
     * @param part the package part holding the data
     */
    public XSSFPersons(PackagePart part) throws IOException {
        super(part);
        try (InputStream is = part.getInputStream()) {
            ctPersonList = PersonListDocument.Factory.parse(is, DEFAULT_XML_OPTIONS).getPersonList();
        } catch (XmlException e) {
            LOG.atWarn().withThrowable(e).log("Unable to read {}, it is ignored", part.getPartName());
        }
    }

    @Override
    protected void commit() throws IOException {
        if (ctPersonList == null) {
            // not parsed, so the part is left as it was read
            return;
        }
        XmlOptions xmlOptions = new XmlOptions(DEFAULT_XML_OPTIONS);
        xmlOptions.setSaveSyntheticDocumentElement(new QName(
                CTPersonList.type.getName().getNamespaceURI(), "personList"));
        try (OutputStream out = getPackagePart().getOutputStream()) {
            ctPersonList.save(out, xmlOptions);
        }
    }

    /**
     * Gets the underlying XML bean of the part. The persons are looked up again after
     * this is called, as the bean can be used to change them.
     *
     * @return the XML bean, or {@code null} if the part could not be parsed
     */
    public CTPersonList getCTPersonList() {
        persons = null;
        return ctPersonList;
    }

    /**
     * Gets a person by id. The first person is returned if several have the id.
     *
     * @param id the id of the person, a GUID in braces; the case of the letters does not matter
     * @return the person, or {@code null} if there is none
     */
    public CTPerson getPerson(String id) {
        if (id == null || ctPersonList == null) {
            return null;
        }
        if (persons == null) {
            Map<String, CTPerson> map = new HashMap<>();
            for (CTPerson person : ctPersonList.getPersonArray()) {
                if (person.getId() != null) {
                    map.putIfAbsent(person.getId().toUpperCase(Locale.ROOT), person);
                }
            }
            persons = map;
        }
        return persons.get(id.toUpperCase(Locale.ROOT));
    }
}
