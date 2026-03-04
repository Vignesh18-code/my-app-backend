package com.vignesh.crm.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RAGService {

    private final VectorStore vectorStore;

    /**
     * Initialize with clinic knowledge on startup
     */
    @PostConstruct
    public void initializeKnowledgeBase() {
        try {
            log.info("🧠 Initializing RAG Knowledge Base (File-based)...");

            List<Document> documents = createClinicKnowledge();
            vectorStore.add(documents);

            log.info("✅ RAG Knowledge Base initialized with {} documents", documents.size());

        } catch (Exception e) {
            log.error("❌ Error initializing knowledge base: {}", e.getMessage(), e);
        }
    }

    /**
     * Search knowledge base using RAG
     */
    public String getContextForQuery(String query) {
        try {
            log.info("🔍 RAG Search: '{}'", query);

            // Search for top 3 most relevant documents
            List<Document> results = vectorStore.similaritySearch(
                    SearchRequest.query(query).withTopK(3).withSimilarityThreshold(0.7)
            );

            if (results.isEmpty()) {
                log.info("ℹ️ No relevant knowledge found for query");
                return "";
            }

            StringBuilder context = new StringBuilder("\n**📚 Relevant Information from Knowledge Base:**\n\n");
            for (Document doc : results) {
                context.append("• ").append(doc.getContent()).append("\n\n");
            }

            log.info("✅ Found {} relevant documents", results.size());
            return context.toString();

        } catch (Exception e) {
            log.error("❌ Error searching knowledge base: {}", e.getMessage());
            return "";
        }
    }

    /**
     * Create clinic knowledge documents (HARDCODED - No database!)
     */
    private List<Document> createClinicKnowledge() {
        List<Document> docs = new ArrayList<>();

        // TREATMENTS
        docs.add(new Document(
                "Physiotherapy: Pain management, sports injury recovery, post-surgery rehabilitation, and chronic pain treatment. " +
                        "Sessions are 45-60 minutes with certified physiotherapists. " +
                        "Price: AED 150-200 per session. Great for back pain, neck pain, sports injuries, and mobility issues.",
                Map.of("category", "TREATMENT", "type", "PHYSIOTHERAPY")
        ));

        docs.add(new Document(
                "Fat Freezing (Cryolipolysis): Non-invasive body contouring treatment that freezes and eliminates stubborn fat cells. " +
                        "Results visible in 2-3 months. No surgery, no downtime. Perfect for belly, thighs, arms, and love handles. " +
                        "Price: AED 500-1500 per area depending on treatment zone. Single session per area usually sufficient.",
                Map.of("category", "TREATMENT", "type", "FAT_FREEZING")
        ));

        docs.add(new Document(
                "DNA Testing: Personalized genetic analysis for health optimization. " +
                        "Includes ancestry insights, health risk assessment, nutrition recommendations, and fitness optimization. " +
                        "Results delivered in 2-3 weeks with detailed report and consultation. " +
                        "Price: AED 800-1200. One-time test, lifetime insights.",
                Map.of("category", "TREATMENT", "type", "DNA")
        ));

        docs.add(new Document(
                "Gut Testing: Comprehensive microbiome analysis for digestive health. " +
                        "Identifies bacterial imbalances, food sensitivities, inflammation markers, and provides personalized diet recommendations. " +
                        "Results in 10-14 days with nutritionist consultation. " +
                        "Price: AED 600-900. Includes follow-up consultation and diet plan.",
                Map.of("category", "TREATMENT", "type", "GUT")
        ));

        docs.add(new Document(
                "Weight Loss Program: Medically supervised comprehensive program. " +
                        "Includes personalized diet plans, fitness coaching, weekly progress monitoring, body composition analysis, and nutritionist consultations. " +
                        "3-month program with guaranteed results if plan is followed. " +
                        "Price: AED 2000-3500 for 3 months. Monthly payment plans available.",
                Map.of("category", "TREATMENT", "type", "WEIGHT_LOSS")
        ));

        docs.add(new Document(
                "Anti-Aging Treatments: Includes Botox, dermal fillers, skin rejuvenation, PRP therapy, and mesotherapy. " +
                        "Personalized treatment plan based on professional skin assessment. " +
                        "Prices: Botox AED 800-1500, Fillers AED 1200-2500, PRP AED 1000-1800 per session. " +
                        "Results last 6-12 months depending on treatment.",
                Map.of("category", "TREATMENT", "type", "ANTI_AGING")
        ));

        docs.add(new Document(
                "Ayurveda Treatments: Traditional holistic healing including Panchakarma detox, Abhyanga massage, Shirodhara therapy, and herbal treatments. " +
                        "Consultation with certified Ayurvedic practitioner to determine your dosha and create personalized treatment plan. " +
                        "Price: AED 200-500 per session depending on treatment type. Package deals available.",
                Map.of("category", "TREATMENT", "type", "AYURVEDA")
        ));

        docs.add(new Document(
                "Diet & Nutrition Plans: Personalized nutrition counseling with certified nutritionists. " +
                        "Includes body composition analysis, metabolic rate testing, customized meal plans, grocery lists, and recipes. " +
                        "Monthly follow-ups and plan adjustments. " +
                        "Price: AED 500-800 per month. Includes weekly check-ins via WhatsApp.",
                Map.of("category", "TREATMENT", "type", "DIET")
        ));

        // PRICING & POLICIES
        docs.add(new Document(
                "Consultation Fees: Initial consultation is FREE for all new patients. " +
                        "Follow-up consultations are AED 200. " +
                        "Specialist consultations (dermatologist, nutritionist, physiotherapist) are AED 300-500 depending on specialty. " +
                        "Free consultations include health assessment and treatment recommendations.",
                Map.of("category", "PRICING", "type", "CONSULTATION")
        ));

        docs.add(new Document(
                "Insurance: We accept most major insurance providers including Daman, Cigna, AXA, Nextcare, Metlife, and ADNIC. " +
                        "Please bring your insurance card for verification at first visit. " +
                        "Some treatments like cosmetic procedures may not be covered and require pre-approval. " +
                        "We can help you submit claims.",
                Map.of("category", "PRICING", "type", "INSURANCE")
        ));

        docs.add(new Document(
                "Payment Methods: We accept cash, all major credit cards (Visa, Mastercard, Amex), debit cards, and bank transfers. " +
                        "Interest-free installment plans available for treatments above AED 2000 (3-6 months). " +
                        "Payment required at time of service unless pre-approved insurance.",
                Map.of("category", "PRICING", "type", "PAYMENT")
        ));

        // FAQ
        docs.add(new Document(
                "Working Hours: Monday to Friday 9:00 AM - 8:00 PM, Saturday 9:00 AM - 6:00 PM. " +
                        "Closed on Sundays and UAE public holidays. " +
                        "Emergency consultations available by appointment. " +
                        "Last appointments accepted 1 hour before closing.",
                Map.of("category", "FAQ", "type", "HOURS")
        ));

        docs.add(new Document(
                "Locations: We have 4 branches in Dubai. " +
                        "1. Marina Branch - Marina Plaza, Dubai Marina (Main branch, all services) " +
                        "2. Downtown Branch - Downtown Boulevard, Downtown Dubai (Full services) " +
                        "3. Mall of Emirates Branch - Al Barsha (Physiotherapy, Anti-aging, Diet) " +
                        "4. JBR Branch - Jumeirah Beach Residence Walk (All services). " +
                        "All branches have parking facilities.",
                Map.of("category", "FAQ", "type", "LOCATION")
        ));

        docs.add(new Document(
                "Appointment Preparation: Please arrive 10 minutes early for check-in. " +
                        "Bring Emirates ID or passport, insurance card (if using insurance), and any previous medical records or test results. " +
                        "Wear comfortable clothing for physical treatments like physiotherapy. " +
                        "Fast for 8-12 hours before blood tests. " +
                        "Avoid caffeine before stress tests.",
                Map.of("category", "FAQ", "type", "PREPARATION")
        ));

        docs.add(new Document(
                "Cancellation Policy: Cancellations must be made at least 24 hours in advance. " +
                        "Late cancellations (less than 24 hours) or no-shows may incur a fee of AED 100. " +
                        "You can cancel via WhatsApp at +971-50-464-8174, phone call, or email. " +
                        "Emergency cancellations are considered case-by-case.",
                Map.of("category", "POLICY", "type", "CANCELLATION")
        ));

        docs.add(new Document(
                "Rescheduling: You can reschedule your appointment anytime with at least 24 hours notice. " +
                        "Contact us via WhatsApp at +971-50-464-8174 or call our hotline. " +
                        "Rescheduling is subject to availability. " +
                        "We'll try our best to accommodate your preferred time slot.",
                Map.of("category", "POLICY", "type", "RESCHEDULE")
        ));

        docs.add(new Document(
                "First Visit: New patients receive a comprehensive health assessment during first consultation (FREE). " +
                        "Bring all medical records, current medications list, and insurance information. " +
                        "Allow 45-60 minutes for initial consultation. " +
                        "We'll create a personalized treatment plan based on your goals and health status.",
                Map.of("category", "FAQ", "type", "FIRST_VISIT")
        ));

        docs.add(new Document(
                "Results Timeline: Physiotherapy: 3-4 weeks for pain relief, 6-8 weeks for full recovery. " +
                        "Fat Freezing: 2-3 months for visible results. " +
                        "Weight Loss: 2-3 kg per month with program adherence. " +
                        "Anti-Aging: Botox 3-7 days, Fillers immediate, lasts 6-12 months. " +
                        "DNA/Gut Testing: Results in 2-3 weeks.",
                Map.of("category", "FAQ", "type", "RESULTS")
        ));

        docs.add(new Document(
                "Safety & Hygiene: All our facilities are DHA (Dubai Health Authority) certified. " +
                        "We follow international hygiene standards. " +
                        "All equipment is sterilized after each use. " +
                        "Treatment rooms are sanitized between patients. " +
                        "All therapists are licensed and certified professionals.",
                Map.of("category", "FAQ", "type", "SAFETY")
        ));

        return docs;
    }

    /**
     * Add new knowledge dynamically (optional)
     */
    public void addKnowledge(String content, String category, String type) {
        Document doc = new Document(content, Map.of("category", category, "type", type));
        vectorStore.add(List.of(doc));
        log.info("✅ Added new knowledge: {} - {}", category, type);
    }
}