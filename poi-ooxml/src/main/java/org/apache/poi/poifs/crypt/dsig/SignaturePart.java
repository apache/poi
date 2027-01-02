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

package org.apache.poi.poifs.crypt.dsig;

import static org.apache.poi.ooxml.POIXMLTypeLoader.DEFAULT_XML_OPTIONS;
import static org.apache.poi.poifs.crypt.dsig.facets.SignatureFacet.MS_DIGSIG_NS;
import static org.apache.poi.poifs.crypt.dsig.facets.SignatureFacet.OO_DIGSIG_NS;
import static org.apache.poi.poifs.crypt.dsig.facets.SignatureFacet.XML_DIGSIG_NS;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import javax.xml.crypto.MarshalException;
import javax.xml.crypto.URIDereferencer;
import javax.xml.crypto.XMLStructure;
import javax.xml.crypto.dsig.Manifest;
import javax.xml.crypto.dsig.Reference;
import javax.xml.crypto.dsig.XMLObject;
import javax.xml.crypto.dsig.XMLSignature;
import javax.xml.crypto.dsig.XMLSignatureException;
import javax.xml.crypto.dsig.XMLSignatureFactory;
import javax.xml.crypto.dsig.dom.DOMValidateContext;
import javax.xml.namespace.NamespaceContext;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpressionException;

import org.apache.logging.log4j.Logger;
import org.apache.poi.logging.PoiLogManager;
import org.apache.poi.EncryptedDocumentException;
import org.apache.poi.ooxml.util.DocumentHelper;
import org.apache.poi.ooxml.util.XPathHelper;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.openxml4j.opc.ContentTypes;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackagePartName;
import org.apache.poi.openxml4j.opc.PackageRelationship;
import org.apache.poi.openxml4j.opc.PackageRelationshipCollection;
import org.apache.poi.openxml4j.opc.PackageRelationshipTypes;
import org.apache.poi.openxml4j.opc.PackagingURIHelper;
import org.apache.poi.poifs.crypt.dsig.facets.OOXMLSignatureFacet;
import org.apache.poi.poifs.crypt.dsig.services.RelationshipTransformService;
import org.apache.xmlbeans.XmlException;
import org.w3.x2000.x09.xmldsig.SignatureDocument;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

public class SignaturePart {
    private static final Logger LOG = PoiLogManager.getLogger(SignaturePart.class);
    private static final String XMLSEC_VALIDATE_MANIFEST = "org.jcp.xml.dsig.validateManifests";
    private static final String XMLSEC_VALIDATE_SECURE = "org.apache.jcp.xml.dsig.secureValidation";


    /**
     * Relationship types which POI signs, but not every version of Office does: signed documents can
     * have these without the signature covering them
     */
    private static final List<String> OPTIONAL_TYPES = List.of("/customXml", "/presProps", "/viewProps");

    /** The relationships of the signatures, which change when a signature is added */
    private static final Set<String> SIGNATURE_TYPES = Set.of(PackageRelationshipTypes.DIGITAL_SIGNATURE_ORIGIN,
        PackageRelationshipTypes.DIGITAL_SIGNATURE, PackageRelationshipTypes.DIGITAL_SIGNATURE_CERTIFICATE);

    /** The content types of the parts of the signatures, in lower case */
    private static final Set<String> SIGNATURE_CONTENT_TYPES = Set.of(ContentTypes.DIGITAL_SIGNATURE_ORIGIN_PART,
        ContentTypes.DIGITAL_SIGNATURE_XML_SIGNATURE_PART, ContentTypes.DIGITAL_SIGNATURE_CERTIFICATE_PART);

    private final PackagePart signaturePart;
    private final SignatureInfo signatureInfo;
    private X509Certificate signer;
    private List<X509Certificate> certChain;

    /* package */ SignaturePart(final PackagePart signaturePart, final SignatureInfo signatureInfo) {
        this.signaturePart = signaturePart;
        this.signatureInfo = signatureInfo;
    }

    /**
     * @return the package part containing the signature
     */
    public PackagePart getPackagePart() {
        return signaturePart;
    }

    /**
     * @return the signer certificate
     */
    public X509Certificate getSigner() {
        return signer;
    }

    /**
     * @return the certificate chain of the signer
     */
    public List<X509Certificate> getCertChain() {
        return certChain;
    }

    /**
     * Helper method for examining the xml signature
     *
     * @return the xml signature document
     * @throws IOException if the xml signature doesn't exist or can't be read
     * @throws XmlException if the xml signature is malformed
     */
    public SignatureDocument getSignatureDocument() throws IOException, XmlException {
        try (InputStream stream = signaturePart.getInputStream()) {
            return SignatureDocument.Factory.parse(stream, DEFAULT_XML_OPTIONS);
        }
    }

    /**
     * @return true, when the xml signature is valid, false otherwise
     *
     * @throws EncryptedDocumentException if the signature can't be extracted or if its malformed
     *
     * @see #validateWithDetails()
     */
    public boolean validate() {
        return validateWithDetails().isValid();
    }

    /**
     * Validates the signature as {@link #validate()} does, and returns more than whether it is valid:
     * if the signed content is unchanged, and the parts and relationships which the signature doesn't cover.
     * <p>
     * {@link #getSigner()} and {@link #getCertChain()} are only set if the signature is valid,
     * {@link SignatureValidation#getSigner()} also if just the signed content is.
     *
     * @return the result, never {@code null}
     *
     * @throws EncryptedDocumentException if the signature can't be extracted or if its malformed
     *
     * @since 6.1.0
     */
    public SignatureValidation validateWithDetails() {
        KeyInfoKeySelector keySelector = new KeyInfoKeySelector();
        XPath xpath = XPathHelper.getFactory().newXPath();
        xpath.setNamespaceContext(new XPathNSContext());

        try {
            Document doc;
            try (InputStream stream = signaturePart.getInputStream()) {
                doc = DocumentHelper.readDocument(stream);
            }

            NodeList nl = (NodeList)xpath.compile("//*[@Id]").evaluate(doc, XPathConstants.NODESET);
            final int length = nl.getLength();
            final Set<String> ids = new HashSet<>();
            for (int i=0; i<length; i++) {
                Element el = (Element)nl.item(i);
                String id = el.getAttribute("Id");
                if (!ids.add(id)) {
                    // the Ids are the only way to resolve a same-document reference, so a duplicate
                    // would let an attacker-supplied element stand in for the signed one
                    LOG.atWarn().log("the signature has more than one element with the Id {}", id);
                    return SignatureValidation.INVALID;
                }
                el.setIdAttribute("Id", true);
            }

            DOMValidateContext domValidateContext = new DOMValidateContext(keySelector, doc);
            domValidateContext.setProperty(XMLSEC_VALIDATE_MANIFEST, Boolean.TRUE);
            domValidateContext.setProperty(XMLSEC_VALIDATE_SECURE, signatureInfo.getSignatureConfig().isSecureValidation());

            URIDereferencer uriDereferencer = signatureInfo.getUriDereferencer();
            domValidateContext.setURIDereferencer(uriDereferencer);

            XMLSignatureFactory xmlSignatureFactory = signatureInfo.getSignatureFactory();
            XMLSignature xmlSignature = xmlSignatureFactory.unmarshalXMLSignature(domValidateContext);

            if (!xmlSignature.validate(domValidateContext) || !hasValidatedManifests(doc, xmlSignature)) {
                return SignatureValidation.INVALID;
            }

            SignatureValidation result = checkCoverage(doc, xmlSignature, keySelector);
            if (result.isValid()) {
                signer = keySelector.getSigner();
                certChain = keySelector.getCertChain();
                extractConfig(doc, xmlSignature);
            }

            return result;
        } catch (IOException e) {
            String s = "error in reading document";
            LOG.atError().withThrowable(e).log(s);
            throw new EncryptedDocumentException(s, e);
        } catch (SAXException e) {
            String s = "error in parsing document";
            LOG.atError().withThrowable(e).log(s);
            throw new EncryptedDocumentException(s, e);
        } catch (XPathExpressionException e) {
            String s = "error in searching document with xpath expression";
            LOG.atError().withThrowable(e).log(s);
            throw new EncryptedDocumentException(s, e);
        } catch (MarshalException e) {
            String s = "error in unmarshalling the signature";
            LOG.atError().withThrowable(e).log(s);
            throw new EncryptedDocumentException(s, e);
        } catch (XMLSignatureException e) {
            for (Throwable t = e; t != null; t = t.getCause()) {
                if (t instanceof OOXMLURIDereferencer.ContentTypeMismatchException) {
                    LOG.atWarn().log("the signature is invalid: {}", t.getMessage());
                    return SignatureValidation.INVALID;
                }
            }
            String s = "error in validating the signature";
            LOG.atError().withThrowable(e).log(s);
            throw new EncryptedDocumentException(s, e);
        }
    }

    /**
     * Checks that every referenced element which carries a ds:Manifest is one whose manifests
     * {@code org.jcp.xml.dsig.validateManifests} validates, i.e. that the reference resolves to a
     * ds:Object of the signature or to a ds:Manifest which is the content of one. A signed object
     * moved into another element keeps its canonical form and so its digest, but the references of
     * its manifest, i.e. of the package parts, would no longer be checked.
     * <p>
     * Manifests which the SignedInfo doesn't reference, e.g. in unsigned XAdES properties, are not
     * relied upon here and are left alone.
     */
    private static boolean hasValidatedManifests(Document doc, XMLSignature xmlSignature) {
        // the Ids of the ds:Object children of ds:Signature and of the ds:Manifest they contain
        Set<String> validated = new HashSet<>();
        for (XMLObject obj : xmlSignature.getObjects()) {
            addId(validated, obj.getId());
            for (XMLStructure content : obj.getContent()) {
                if (content instanceof Manifest) {
                    addId(validated, ((Manifest)content).getId());
                }
            }
        }

        for (Reference ref : xmlSignature.getSignedInfo().getReferences()) {
            String uri = ref.getURI();
            if (uri == null || !uri.startsWith("#")) {
                continue;
            }
            String id = uri.substring(1);
            Element referenced = doc.getElementById(id);
            // keying this on the manifest instead of the reference type keeps a reference without a
            // Type attribute from skipping the check
            if (referenced == null || validated.contains(id) || !hasManifest(referenced)) {
                continue;
            }
            LOG.atWarn().log("the manifest in the referenced {} with the Id {} is not validated, " +
                "as it isn't the content of a ds:Object of the signature", referenced.getLocalName(), id);
            return false;
        }
        return true;
    }

    private static void addId(Set<String> ids, String id) {
        if (id != null) {
            ids.add(id);
        }
    }

    private static boolean hasManifest(Element referenced) {
        return (XML_DIGSIG_NS.equals(referenced.getNamespaceURI()) && "Manifest".equals(referenced.getLocalName()))
            || referenced.getElementsByTagNameNS(XML_DIGSIG_NS, "Manifest").getLength() > 0;
    }

    /**
     * Collects the parts and relationships which are not covered by the signature, i.e. which the package
     * has, but the signature doesn't list. The signature is not valid with such a relationship if
     * <ul>
     * <li>a signed relationship of the same source has the same type, as the package could resolve
     *     that type to the one which is not covered, or</li>
     * <li>the source is the package or a signed part, and the type is one which is signed when it is
     *     present, so the relationship was added later, e.g. a header in a document without one</li>
     * </ul>
     * Other types, e.g. the document properties, are left out by the signers.
     */
    private SignatureValidation checkCoverage(Document doc, XMLSignature xmlSignature, KeyInfoKeySelector keySelector)
    throws XMLSignatureException {
        // the relationship ids and types per relationships part, which are listed in the transforms
        // of the manifests in the objects referenced by the (validated) SignedInfo
        Map<String,Set<String>> signedIds = new HashMap<>();
        Map<String,Set<String>> signedTypes = new HashMap<>();
        Set<String> signedParts = new HashSet<>();
        // the relationships parts of the package and of the parts which the manifests reference
        Set<String> signedSources = new HashSet<>();
        signedSources.add(relationshipPartKey(PackagingURIHelper.PACKAGE_ROOT_PART_NAME));
        for (Reference ref : xmlSignature.getSignedInfo().getReferences()) {
            String uri = ref.getURI();
            Element obj = (uri == null || !uri.startsWith("#")) ? null : doc.getElementById(uri.substring(1));
            if (obj == null) {
                continue;
            }
            NodeList refs = obj.getElementsByTagNameNS(XML_DIGSIG_NS, "Reference");
            for (int i=0; i<refs.getLength(); i++) {
                Element manifestRef = (Element)refs.item(i);
                if (!"Manifest".equals(manifestRef.getParentNode().getLocalName())) {
                    continue;
                }
                PackagePartName name = referencedPartName(manifestRef.getAttribute("URI"));
                if (name == null) {
                    continue;
                }
                if (!hasRelationshipTransform(manifestRef)) {
                    if (!name.isRelationshipPartURI()) {
                        signedParts.add(partKey(name));
                        signedSources.add(relationshipPartKey(name));
                    }
                    continue;
                }
                String partName = partKey(name);
                addAttributes(manifestRef, "RelationshipReference", "SourceId", signedIds.computeIfAbsent(partName, k -> new HashSet<>()));
                addAttributes(manifestRef, "RelationshipsGroupReference", "SourceType", signedTypes.computeIfAbsent(partName, k -> new HashSet<>()));
            }
        }

        boolean valid = true;
        List<PackageRelationship> unsignedRelationships = new ArrayList<>();
        String packageRelationships = relationshipPartKey(PackagingURIHelper.PACKAGE_ROOT_PART_NAME);
        for (Map.Entry<PackagePart,PackagePart> me : getRelationshipParts().entrySet()) {
            PackagePart pp = me.getKey();
            PackagePart source = me.getValue();
            String partName = partKey(pp.getPartName());
            PackageRelationshipCollection prc;
            try {
                prc = new PackageRelationshipCollection(signatureInfo.getOpcPackage(), source);
                // the constructor has read the relationships of the source, or of the package without one
                prc.clear();
                prc.parseRelationshipsPart(pp);
            } catch (InvalidFormatException e) {
                throw new XMLSignatureException("Invalid relationship descriptor: " + pp.getPartName().getName(), e);
            }
            Set<String> ids = signedIds.getOrDefault(partName, Set.of());
            Set<String> groupTypes = signedTypes.getOrDefault(partName, Set.of());
            boolean signedSource = signedSources.contains(partName);
            Set<String> types = new HashSet<>();
            for (PackageRelationship rel : prc) {
                if (ids.contains(rel.getId())) {
                    types.add(rel.getRelationshipType());
                }
            }
            for (PackageRelationship rel : prc) {
                String type = rel.getRelationshipType();
                if (ids.contains(rel.getId()) || groupTypes.contains(type)) {
                    continue;
                }
                // the relationships of a part which doesn't exist are not read by the package
                if (!SIGNATURE_TYPES.contains(type) && (source != null || partName.equals(packageRelationships))) {
                    unsignedRelationships.add(rel);
                }
                if (types.contains(type) || (signedSource && isAlwaysSigned(type))) {
                    LOG.atWarn().log("relationship {} in {} is not covered by the signature", rel.getId(), pp.getPartName().getName());
                    valid = false;
                }
            }
        }
        return new SignatureValidation(valid, true, getUnsignedParts(signedParts), unsignedRelationships,
            keySelector.getSigner(), keySelector.getCertChain());
    }

    private List<PackagePart> getUnsignedParts(Set<String> signedParts) throws XMLSignatureException {
        List<PackagePart> unsigned = new ArrayList<>();
        try {
            for (PackagePart part : signatureInfo.getOpcPackage().getParts()) {
                if (!part.isRelationshipPart() && !signedParts.contains(partKey(part.getPartName()))
                    && !SIGNATURE_CONTENT_TYPES.contains(part.getContentType().toLowerCase(Locale.ROOT))) {
                    unsigned.add(part);
                }
            }
        } catch (InvalidFormatException e) {
            throw new XMLSignatureException("Can't read the parts of the package", e);
        }
        return unsigned;
    }

    private static boolean isAlwaysSigned(String relationshipType) {
        return OOXMLSignatureFacet.isSignedRelationship(relationshipType)
            && OPTIONAL_TYPES.stream().noneMatch(relationshipType::endsWith);
    }

    /**
     * @return the name of the part a manifest reference resolves to, in the same way as
     *          {@link OOXMLURIDereferencer} does it, or {@code null} if it isn't a part name.
     *          The reference can have the decoded name, whereas the package has the encoded one
     */
    private static PackagePartName referencedPartName(String uri) {
        try {
            String path = new URI(uri).getPath();
            return path == null || path.isEmpty() ? null : PackagingURIHelper.createPartName(path);
        } catch (URISyntaxException | InvalidFormatException e) {
            LOG.atDebug().withThrowable(e).log("not a part name: {}", uri);
            return null;
        }
    }

    private static String partKey(PackagePartName name) {
        return name.getName().toLowerCase(Locale.ROOT);
    }

    private static String relationshipPartKey(PackagePartName source) {
        return partKey(PackagingURIHelper.getRelationshipPartName(source));
    }

    /**
     * The package loads the relationships of a part from the part with the matching name, whatever its
     * content type is, so these are looked up in the same way. The parts declared as relationship parts
     * are included too.
     *
     * @return the relationship parts with their source, which is {@code null} for the package, and for
     *          a relationship part whose source doesn't exist
     */
    private Map<PackagePart,PackagePart> getRelationshipParts() throws XMLSignatureException {
        OPCPackage pkg = signatureInfo.getOpcPackage();
        Map<PackagePart,PackagePart> relParts = new LinkedHashMap<>();
        pkg.getPartsByContentType(ContentTypes.RELATIONSHIPS_PART).forEach(part -> relParts.put(part, null));
        try {
            addRelationshipPart(pkg, PackagingURIHelper.PACKAGE_ROOT_PART_NAME, null, relParts);
            for (PackagePart part : pkg.getParts()) {
                if (!part.isRelationshipPart()) {
                    addRelationshipPart(pkg, part.getPartName(), part, relParts);
                }
            }
        } catch (InvalidFormatException e) {
            throw new XMLSignatureException("Can't read the parts of the package", e);
        }
        return relParts;
    }

    private static void addRelationshipPart(OPCPackage pkg, PackagePartName sourceName, PackagePart source,
            Map<PackagePart,PackagePart> relParts) {
        PackagePartName relName = PackagingURIHelper.getRelationshipPartName(sourceName);
        PackagePart relPart = relName == null ? null : pkg.getPart(relName);
        if (relPart != null) {
            relParts.put(relPart, source);
        }
    }

    private static boolean hasRelationshipTransform(Element manifestRef) {
        NodeList transforms = manifestRef.getElementsByTagNameNS(XML_DIGSIG_NS, "Transform");
        for (int i=0; i<transforms.getLength(); i++) {
            if (RelationshipTransformService.TRANSFORM_URI.equals(((Element)transforms.item(i)).getAttribute("Algorithm"))) {
                return true;
            }
        }
        return false;
    }

    private static void addAttributes(Element manifestRef, String localName, String attribute, Set<String> values) {
        NodeList nl = manifestRef.getElementsByTagNameNS(OO_DIGSIG_NS, localName);
        for (int i=0; i<nl.getLength(); i++) {
            values.add(((Element)nl.item(i)).getAttribute(attribute));
        }
    }

    private void extractConfig(final Document doc, final XMLSignature xmlSignature) throws XPathExpressionException {
        SignatureConfig signatureConfig = signatureInfo.getSignatureConfig();
        if (!signatureConfig.isUpdateConfigOnValidate()) {
            return;
        }

        signatureConfig.setSigningCertificateChain(certChain);
        signatureConfig.setSignatureMethodFromUri(xmlSignature.getSignedInfo().getSignatureMethod().getAlgorithm());

        final XPath xpath = XPathHelper.getFactory().newXPath();
        xpath.setNamespaceContext(new XPathNSContext());

        final Map<String,Consumer<String>> m = new HashMap<>();
        m.put("//mdssi:SignatureTime/mdssi:Value", signatureConfig::setExecutionTime);
        m.put("//xd:ClaimedRole", signatureConfig::setXadesRole);
        m.put("//dsss:SignatureComments", signatureConfig::setSignatureDescription);
        m.put("//xd:QualifyingProperties//xd:SignedSignatureProperties//ds:DigestMethod/@Algorithm", signatureConfig::setXadesDigestAlgo);
        m.put("//ds:CanonicalizationMethod", signatureConfig::setCanonicalizationMethod);
        m.put("//xd:CommitmentTypeId/xd:Description", signatureConfig::setCommitmentType);

        for (Map.Entry<String,Consumer<String>> me : m.entrySet()) {
            String val = (String)xpath.compile(me.getKey()).evaluate(doc, XPathConstants.STRING);
            me.getValue().accept(val);
        }
    }

    private class XPathNSContext implements NamespaceContext {
        final Map<String,String> nsMap = new HashMap<>();

        {
            signatureInfo.getSignatureConfig().getNamespacePrefixes().forEach((k,v) -> nsMap.put(v,k));
            nsMap.put("dsss", MS_DIGSIG_NS);
            nsMap.put("ds", XML_DIGSIG_NS);
        }

        public String getNamespaceURI(String prefix) {
            return nsMap.get(prefix);
        }
        @SuppressWarnings("rawtypes")
        @Override
        public Iterator getPrefixes(String val) {
            return null;
        }
        public String getPrefix(String uri) {
            return null;
        }
    }
}
