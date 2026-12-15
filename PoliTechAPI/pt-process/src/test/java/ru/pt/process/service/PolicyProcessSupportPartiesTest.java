package ru.pt.process.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.pt.api.dto.exception.BadRequestException;
import ru.pt.api.dto.policy.InsuranceContractPolicy;
import ru.pt.api.dto.policyv3.PolicyDTO;
import ru.pt.api.dto.policyv3.PolicyHolder;
import ru.pt.api.dto.policyv3.Subject;
import ru.pt.api.dto.policyv3.SubjectRole;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PolicyProcessSupportPartiesTest {

    private PolicyProcessSupport support;

    @BeforeEach
    void setUp() {
        support = new PolicyProcessSupport(null, null, null, null, null, null);
    }

    @Test
    void forcesPolicyHolderPartyIdPhAndClearsMaster() {
        PolicyDTO dto = new PolicyDTO();
        PolicyHolder holder = new PolicyHolder();
        Map<String, Object> party = new HashMap<>();
        party.put("partyId", "X");
        party.put("masterPartyId", "SOMETHING");
        holder.setAdditionalAttribute("party", party);
        dto.setPolicyHolder(holder);

        support.enrichContractParties(InsuranceContractPolicy.wrap(dto));

        @SuppressWarnings("unchecked")
        Map<String, Object> resultParty = (Map<String, Object>) holder.getAdditionalAttributes().get("party");
        assertEquals("PH", resultParty.get("partyId"));
        assertFalse(resultParty.containsKey("masterPartyId"));
    }

    @Test
    void createsPolicyHolderWhenMissing() {
        PolicyDTO dto = new PolicyDTO();

        support.enrichContractParties(InsuranceContractPolicy.wrap(dto));

        assertTrue(dto.getPolicyHolder() != null);
        @SuppressWarnings("unchecked")
        Map<String, Object> party = (Map<String, Object>) dto.getPolicyHolder().getAdditionalAttributes().get("party");
        assertEquals("PH", party.get("partyId"));
    }

    @Test
    void zeroMasterPhLeavesSubjectsUnchanged() {
        PolicyDTO dto = new PolicyDTO();
        Subject subject = subjectWithParty("IO1", null);
        dto.setSubjects(List.of(subject));

        support.enrichContractParties(InsuranceContractPolicy.wrap(dto));

        assertEquals("IO1", partyId(subject));
        assertNull(masterPartyId(subject));
        assertTrue(subject.getRoles().isEmpty());
    }

    @Test
    void oneMasterPhSetsPartyIdAndAddsRole() {
        PolicyDTO dto = new PolicyDTO();
        Subject subject = subjectWithParty("IO1", "PH");
        subject.getRoles().add(new SubjectRole("IP"));
        dto.setSubjects(List.of(subject));

        InsuranceContractPolicy policy = InsuranceContractPolicy.wrap(dto);
        support.enrichContractParties(policy);

        assertEquals("PH", partyId(subject));
        assertEquals("PH", masterPartyId(subject));
        assertTrue(hasRole(subject, "PH"));
        assertTrue(hasRole(subject, "IP"));

        String json = policy.toJson();
        assertTrue(json.contains("\"partyId\" : \"PH\""));
        assertTrue(json.contains("\"role\" : \"PH\""));
    }

    @Test
    void masterPhOnly_isIdempotentOnSecondEnrich() {
        PolicyDTO dto = new PolicyDTO();
        Subject subject = subjectWithParty(null, "PH");
        subject.getRoles().add(new SubjectRole("PAYER"));
        dto.setSubjects(List.of(subject));

        InsuranceContractPolicy policy = InsuranceContractPolicy.wrap(dto);
        support.enrichContractParties(policy);
        support.enrichContractParties(policy);

        assertEquals("PH", partyId(subject));
        assertEquals("PH", masterPartyId(subject));
        assertTrue(hasRole(subject, "PH"));
        assertTrue(hasRole(subject, "PAYER"));
        assertEquals(2, subject.getRoles().size());
    }

    @Test
    void twoMasterPhRejected() {
        PolicyDTO dto = new PolicyDTO();
        dto.setSubjects(List.of(
                subjectWithParty("A", "PH"),
                subjectWithParty("B", "PH")));

        BadRequestException ex = assertThrows(
                BadRequestException.class,
                () -> support.enrichContractParties(InsuranceContractPolicy.wrap(dto)));
        assertEquals("subjects: несколько ссылок masterPartyId=PH", ex.getMessage());
    }

    @Test
    void partyIdPhRejected() {
        PolicyDTO dto = new PolicyDTO();
        dto.setSubjects(List.of(subjectWithParty("PH", null)));

        BadRequestException ex = assertThrows(
                BadRequestException.class,
                () -> support.enrichContractParties(InsuranceContractPolicy.wrap(dto)));
        assertEquals("subjects: partyId=PH запрещён", ex.getMessage());
    }

    @Test
    void rolePhRejected() {
        PolicyDTO dto = new PolicyDTO();
        Subject subject = subjectWithParty("IO1", null);
        subject.getRoles().add(new SubjectRole("PH"));
        dto.setSubjects(List.of(subject));

        BadRequestException ex = assertThrows(
                BadRequestException.class,
                () -> support.enrichContractParties(InsuranceContractPolicy.wrap(dto)));
        assertEquals("subjects: роль PH запрещена", ex.getMessage());
    }

    @Test
    void foreignMasterPartyIdRejected() {
        PolicyDTO dto = new PolicyDTO();
        dto.setSubjects(List.of(subjectWithParty("IO1", "OTHER")));

        BadRequestException ex = assertThrows(
                BadRequestException.class,
                () -> support.enrichContractParties(InsuranceContractPolicy.wrap(dto)));
        assertEquals("subjects: masterPartyId должен быть пустым или PH", ex.getMessage());
    }

    @Test
    void ioForcesPartyIdIo() {
        PolicyDTO dto = policyWithHolderPerson("Alice");
        ru.pt.api.dto.policy.InsuredObject io = new ru.pt.api.dto.policy.InsuredObject();
        io.setAdditionalAttributes(new HashMap<>());

        support.enrichInsuredObjectParties(InsuranceContractPolicy.wrap(dto), io);

        assertEquals("IO", ioPartyId(io));
    }

    @Test
    void ioRejectsForeignPartyId() {
        PolicyDTO dto = policyWithHolderPerson("Alice");
        ru.pt.api.dto.policy.InsuredObject io = new ru.pt.api.dto.policy.InsuredObject();
        Map<String, Object> attrs = new HashMap<>();
        attrs.put("party", Map.of("partyId", "X"));
        io.setAdditionalAttributes(attrs);

        BadRequestException ex = assertThrows(
                BadRequestException.class,
                () -> support.enrichInsuredObjectParties(InsuranceContractPolicy.wrap(dto), io));
        assertEquals("insuredObject: partyId должен быть пустым или IO", ex.getMessage());
    }

    @Test
    void ioMasterPhCopiesHolderAndAddsLinkSubject() {
        PolicyDTO dto = policyWithHolderPerson("Alice");
        ru.pt.api.dto.policy.InsuredObject io = new ru.pt.api.dto.policy.InsuredObject();
        Map<String, Object> attrs = new HashMap<>();
        Map<String, Object> party = new HashMap<>();
        party.put("masterPartyId", "PH");
        attrs.put("party", party);
        attrs.put("person", Map.of("name", "Bob"));
        List<Map<String, Object>> subjects = new ArrayList<>();
        subjects.add(Map.of(
                "party", new HashMap<>(Map.of("masterPartyId", "PH")),
                "roles", List.of(Map.of("role", "PAYER"))));
        attrs.put("subjects", subjects);
        io.setAdditionalAttributes(attrs);

        support.enrichInsuredObjectParties(InsuranceContractPolicy.wrap(dto), io);

        assertEquals("IO", ioPartyId(io));
        assertEquals("PH", ioMasterPartyId(io));
        @SuppressWarnings("unchecked")
        Map<String, Object> person = (Map<String, Object>) io.getAdditionalAttributes().get("person");
        assertEquals("Alice", person.get("name"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> resultSubjects =
                (List<Map<String, Object>>) io.getAdditionalAttributes().get("subjects");
        assertEquals(2, resultSubjects.size());

        Map<String, Object> payer = resultSubjects.get(0);
        @SuppressWarnings("unchecked")
        Map<String, Object> payerParty = (Map<String, Object>) payer.get("party");
        assertEquals("PH", payerParty.get("partyId"));
        assertTrue(roleList(payer).contains("PAYER"));
        assertTrue(roleList(payer).contains("PH"));

        Map<String, Object> link = resultSubjects.get(1);
        @SuppressWarnings("unchecked")
        Map<String, Object> linkParty = (Map<String, Object>) link.get("party");
        assertEquals("IO", linkParty.get("partyId"));
        assertEquals("IO", linkParty.get("masterPartyId"));
        assertTrue(roleList(link).contains("PH"));
        assertTrue(roleList(link).contains("IO"));
    }

    @Test
    void ioSubjectsNormalizeAndMergeByPartyId() {
        PolicyDTO dto = policyWithHolderPerson("Alice");
        ru.pt.api.dto.policy.InsuredObject io = new ru.pt.api.dto.policy.InsuredObject();
        Map<String, Object> attrs = new HashMap<>();
        List<Map<String, Object>> subjects = new ArrayList<>();
        subjects.add(Map.of(
                "party", new HashMap<>(Map.of("masterPartyId", "PH")),
                "roles", List.of(Map.of("role", "PAYER"))));
        subjects.add(Map.of(
                "party", new HashMap<>(Map.of("masterPartyId", "PH")),
                "roles", List.of(Map.of("role", "CONTACT"))));
        subjects.add(Map.of(
                "party", new HashMap<>(Map.of("masterPartyId", "IO")),
                "roles", List.of(Map.of("role", "IP"))));
        attrs.put("subjects", subjects);
        io.setAdditionalAttributes(attrs);

        support.enrichInsuredObjectParties(InsuranceContractPolicy.wrap(dto), io);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> resultSubjects =
                (List<Map<String, Object>>) io.getAdditionalAttributes().get("subjects");
        assertEquals(2, resultSubjects.size());

        Map<String, Object> ph = resultSubjects.stream()
                .filter(s -> "PH".equals(((Map<?, ?>) s.get("party")).get("partyId")))
                .findFirst()
                .orElseThrow();
        assertTrue(roleList(ph).contains("PAYER"));
        assertTrue(roleList(ph).contains("CONTACT"));
        assertTrue(roleList(ph).contains("PH"));

        Map<String, Object> ioSub = resultSubjects.stream()
                .filter(s -> "IO".equals(((Map<?, ?>) s.get("party")).get("partyId")))
                .findFirst()
                .orElseThrow();
        assertTrue(roleList(ioSub).contains("IP"));
        assertTrue(roleList(ioSub).contains("IO"));
    }

    @Test
    void ioRejectsSubjectPartyIdPhWithoutMaster() {
        PolicyDTO dto = policyWithHolderPerson("Alice");
        ru.pt.api.dto.policy.InsuredObject io = new ru.pt.api.dto.policy.InsuredObject();
        Map<String, Object> attrs = new HashMap<>();
        attrs.put("subjects", List.of(Map.of(
                "party", new HashMap<>(Map.of("partyId", "PH")),
                "roles", List.of())));
        io.setAdditionalAttributes(attrs);

        BadRequestException ex = assertThrows(
                BadRequestException.class,
                () -> support.enrichInsuredObjectParties(InsuranceContractPolicy.wrap(dto), io));
        assertEquals("insuredObject.subjects: partyId=PH/IO запрещён", ex.getMessage());
    }

    private static PolicyDTO policyWithHolderPerson(String name) {
        PolicyDTO dto = new PolicyDTO();
        PolicyHolder holder = new PolicyHolder();
        holder.setAdditionalAttribute("person", new HashMap<>(Map.of("name", name)));
        Map<String, Object> party = new HashMap<>();
        party.put("partyId", "PH");
        holder.setAdditionalAttribute("party", party);
        dto.setPolicyHolder(holder);
        return dto;
    }

    @SuppressWarnings("unchecked")
    private static String ioPartyId(ru.pt.api.dto.policy.InsuredObject io) {
        Map<String, Object> party = (Map<String, Object>) io.getAdditionalAttributes().get("party");
        Object value = party.get("partyId");
        return value == null ? null : value.toString();
    }

    @SuppressWarnings("unchecked")
    private static String ioMasterPartyId(ru.pt.api.dto.policy.InsuredObject io) {
        Map<String, Object> party = (Map<String, Object>) io.getAdditionalAttributes().get("party");
        Object value = party.get("masterPartyId");
        return value == null ? null : value.toString();
    }

    @SuppressWarnings("unchecked")
    private static List<String> roleList(Map<String, Object> subject) {
        Object rolesRaw = subject.get("roles");
        if (!(rolesRaw instanceof List<?> roles)) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (Object role : roles) {
            if (role instanceof Map<?, ?> roleMap && roleMap.get("role") != null) {
                result.add(roleMap.get("role").toString());
            }
        }
        return result;
    }

    private static Subject subjectWithParty(String partyId, String masterPartyId) {
        Subject subject = new Subject();
        Map<String, Object> party = new HashMap<>();
        if (partyId != null) {
            party.put("partyId", partyId);
        }
        if (masterPartyId != null) {
            party.put("masterPartyId", masterPartyId);
        }
        subject.setAdditionalAttribute("party", party);
        subject.setRoles(new ArrayList<>());
        return subject;
    }

    @SuppressWarnings("unchecked")
    private static String partyId(Subject subject) {
        Map<String, Object> party = (Map<String, Object>) subject.getAdditionalAttributes().get("party");
        Object value = party.get("partyId");
        return value == null ? null : value.toString();
    }

    @SuppressWarnings("unchecked")
    private static String masterPartyId(Subject subject) {
        Map<String, Object> party = (Map<String, Object>) subject.getAdditionalAttributes().get("party");
        Object value = party.get("masterPartyId");
        return value == null ? null : value.toString();
    }

    private static boolean hasRole(Subject subject, String role) {
        return subject.getRoles().stream().anyMatch(r -> role.equals(r.getRole()));
    }
}
