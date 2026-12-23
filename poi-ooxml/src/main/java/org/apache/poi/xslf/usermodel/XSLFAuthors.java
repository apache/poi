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

import static org.apache.poi.ooxml.POIXMLTypeLoader.DEFAULT_XML_OPTIONS;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import javax.xml.namespace.QName;

import com.microsoft.schemas.office.powerpoint.x2018.x8.main.AuthorLstDocument;
import com.microsoft.schemas.office.powerpoint.x2018.x8.main.CTAuthor;
import com.microsoft.schemas.office.powerpoint.x2018.x8.main.CTAuthorList;
import org.apache.logging.log4j.Logger;
import org.apache.poi.logging.PoiLogManager;
import org.apache.poi.ooxml.POIXMLDocumentPart;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.util.LocaleUtil;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlOptions;

/**
 * The authors part of a presentation ({@code ppt/authors.xml}): the people who wrote the
 * modern comments of the presentation, see {@link XSLFModernComment#getAuthorId()}. The authors
 * of the comments of the older kind are in {@link XSLFCommentAuthors}.
 * <p>
 * A part that cannot be parsed is logged and left as it is: it has no authors, and saving the
 * presentation writes it back unchanged.
 *
 * @since 6.1.0
 */
public class XSLFAuthors extends POIXMLDocumentPart {
    private static final Logger LOG = PoiLogManager.getLogger(XSLFAuthors.class);

    private CTAuthorList ctAuthorList;
    private Map<String, CTAuthor> authors;

    /**
     * Construct an empty part for a new presentation.
     */
    XSLFAuthors() {
        ctAuthorList = CTAuthorList.Factory.newInstance();
    }

    /**
     * Construct the part from a package part
     *
     * @param part the package part holding the data
     */
    XSLFAuthors(PackagePart part) throws IOException {
        super(part);
        try (InputStream is = part.getInputStream()) {
            ctAuthorList = AuthorLstDocument.Factory.parse(is, DEFAULT_XML_OPTIONS).getAuthorLst();
        } catch (XmlException e) {
            LOG.atWarn().withThrowable(e).log("Unable to read {}, it is ignored", part.getPartName());
        }
    }

    @Override
    protected void commit() throws IOException {
        if (ctAuthorList == null) {
            // not parsed, so the part is left as it was read
            return;
        }
        XmlOptions xmlOptions = new XmlOptions(DEFAULT_XML_OPTIONS);
        xmlOptions.setSaveSyntheticDocumentElement(new QName(
                CTAuthorList.type.getName().getNamespaceURI(), "authorLst"));
        try (OutputStream out = getPackagePart().getOutputStream()) {
            ctAuthorList.save(out, xmlOptions);
        }
    }

    /**
     * Gets the underlying XML bean of the part. The authors are looked up again after
     * this is called, as the bean can be used to change them.
     *
     * @return the XML bean, or {@code null} if the part could not be parsed
     */
    public CTAuthorList getCTAuthorList() {
        authors = null;
        return ctAuthorList;
    }

    /**
     * Gets an author by id. The first author is returned if several have the id.
     *
     * @param id the id of the author, a GUID in braces; the case of the letters does not matter
     * @return the author, or {@code null} if there is none
     */
    public CTAuthor getAuthor(String id) {
        if (id == null || ctAuthorList == null) {
            return null;
        }
        if (authors == null) {
            Map<String, CTAuthor> map = new HashMap<>();
            for (CTAuthor author : ctAuthorList.getAuthorArray()) {
                if (author.getId() != null) {
                    map.putIfAbsent(author.getId().toUpperCase(Locale.ROOT), author);
                }
            }
            authors = map;
        }
        return authors.get(id.toUpperCase(Locale.ROOT));
    }

    /**
     * Gets an author by name. The first author is returned if several have the name.
     *
     * @param name the name of the author
     * @return the author, or {@code null} if there is none
     * @since 6.1.0
     */
    public CTAuthor getAuthorByName(String name) {
        if (name == null || ctAuthorList == null) {
            return null;
        }
        for (CTAuthor author : ctAuthorList.getAuthorArray()) {
            if (name.equals(author.getName())) {
                return author;
            }
        }
        return null;
    }

    /**
     * Adds an author who is not a user of an identity provider, as an author is that Apache
     * POI knows by name only: the author has a new id, the name as user id and the provider
     * {@code None}.
     *
     * @param name the name of the author
     * @param initials the initials of the author, or {@code null} to make them from the name
     * @return the new author
     * @throws IllegalStateException if the part could not be parsed
     * @since 6.1.0
     */
    public CTAuthor createAuthor(String name, String initials) {
        String authorName = name == null ? "" : name;
        CTAuthor author = list().addNewAuthor();
        author.setId(newId());
        author.setName(authorName);
        String authorInitials = initials != null ? initials : authorName
                .replaceAll("(?<!\\s)\\s*(\\w)\\S*", "$1").toUpperCase(LocaleUtil.getUserLocale());
        if (!authorInitials.isEmpty()) {
            author.setInitials(authorInitials);
        }
        author.setUserId(authorName);
        author.setProviderId("None");
        authors = null;
        return author;
    }

    /**
     * Gets the author with a name, adding one if the presentation has none.
     */
    CTAuthor getOrCreateAuthor(String name) {
        CTAuthor author = getAuthorByName(name == null ? "" : name);
        return author != null ? author : createAuthor(name, null);
    }

    /**
     * Gets the author of this presentation who is an author of another presentation: the one
     * with the same id, or else a copy that is added.
     */
    CTAuthor importAuthor(CTAuthor src) {
        CTAuthor author = getAuthor(src.getId());
        if (author == null) {
            author = list().addNewAuthor();
            author.set(src);
            authors = null;
        }
        return author;
    }

    private CTAuthorList list() {
        if (ctAuthorList == null) {
            throw new IllegalStateException("The authors of the presentation could not be read, so none can be added");
        }
        return ctAuthorList;
    }

    /**
     * @return a new id for an author or a comment, a GUID in braces
     */
    static String newId() {
        return "{" + UUID.randomUUID().toString().toUpperCase(Locale.ROOT) + "}";
    }
}
