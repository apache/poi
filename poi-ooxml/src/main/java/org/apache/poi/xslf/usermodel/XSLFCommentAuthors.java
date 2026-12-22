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

import org.apache.poi.util.LocaleUtil;
import org.apache.xmlbeans.XmlOptions;
import javax.xml.namespace.QName;
import java.io.OutputStream;
import java.io.IOException;
import java.io.InputStream;

import org.apache.poi.ooxml.POIXMLDocumentPart;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.util.Beta;
import org.apache.xmlbeans.XmlException;
import org.openxmlformats.schemas.presentationml.x2006.main.CTCommentAuthor;
import org.openxmlformats.schemas.presentationml.x2006.main.CTCommentAuthorList;
import org.openxmlformats.schemas.presentationml.x2006.main.CmAuthorLstDocument;

@Beta
public class XSLFCommentAuthors extends POIXMLDocumentPart {
    private final CTCommentAuthorList _authors;
    
    /**
     * Create a new set of slide comments
     */
    XSLFCommentAuthors() {
       super();
       CmAuthorLstDocument doc = CmAuthorLstDocument.Factory.newInstance();
       _authors = doc.addNewCmAuthorLst();
    }

    /**
     * Construct a SpreadsheetML slide authors from a package part
     *
     * @param part the package part holding the comment authors data,
     * the content type must be <code>application/vnd.openxmlformats-officedocument.commentAuthors+xml</code>
     * 
     * @since 3.14-Beta1
     */
    XSLFCommentAuthors(PackagePart part) throws IOException, XmlException {
        super(part);
        try (InputStream stream = getPackagePart().getInputStream()) {
            CmAuthorLstDocument doc = CmAuthorLstDocument.Factory.parse(stream, DEFAULT_XML_OPTIONS);
            _authors = doc.getCmAuthorLst();
        }
    }
    
    public CTCommentAuthorList getCTCommentAuthorsList() {
       return _authors;
    }
    
    /**
     * Gets the author with a name, adding the author if the presentation does not have one of
     * that name.
     *
     * @param name the name of the author
     * @return the author
     * @since 6.1.0
     */
    public CTCommentAuthor getOrCreateAuthor(String name) {
        if (name == null) {
            throw new IllegalArgumentException("author must not be null");
        }
        long maxId = -1;
        for (CTCommentAuthor author : _authors.getCmAuthorArray()) {
            maxId = Math.max(author.getId(), maxId);
            if (name.equals(author.getName())) {
                return author;
            }
        }
        CTCommentAuthor author = _authors.addNewCmAuthor();
        author.setId(maxId + 1);
        author.setName(name);
        // (?<!\s) only lets a match start at the beginning of a whitespace run, which is where the
        // leftmost match starts anyway - it avoids quadratic backtracking on long runs of whitespace
        author.setInitials(name.replaceAll("(?<!\\s)\\s*(\\w)\\S*", "$1").toUpperCase(LocaleUtil.getUserLocale()));
        // the index of the last comment of the author, and which of the colours for authors is theirs
        author.setLastIdx(0);
        author.setClrIdx(_authors.sizeOfCmAuthorArray() - 1);
        return author;
    }

    public CTCommentAuthor getAuthorById(long id) {
       // TODO Have a map
       for (CTCommentAuthor author : _authors.getCmAuthorArray()) {
          if (author.getId() == id) {
             return author;
          }
       }
       return null;
    }

    @Override
    protected void commit() throws IOException {
        XmlOptions xmlOptions = new XmlOptions(DEFAULT_XML_OPTIONS);
        xmlOptions.setSaveSyntheticDocumentElement(new QName(
                CTCommentAuthorList.type.getName().getNamespaceURI(), "cmAuthorLst"));
        try (OutputStream out = getPackagePart().getOutputStream()) {
            _authors.save(out, xmlOptions);
        }
    }
}
