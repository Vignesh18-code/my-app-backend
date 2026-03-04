package com.vignesh.crm.service;

import com.vignesh.crm.dto.ChatRequest;
import com.vignesh.crm.dto.ChatResponse;
import com.vignesh.crm.entity.Appointment;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatService {

    private final ChatClient.Builder chatClientBuilder;
    private final AppointmentService appointmentService;
    private final RAGService ragService;

    // Store conversation context in memory (sessionId -> context)
    private final Map<String, ConversationContext> conversationStore = new ConcurrentHashMap<>();

    // Rate limiting per session
    private final Map<String, SessionRateLimit> rateLimitStore = new ConcurrentHashMap<>();

    private static final int MAX_REQUESTS_PER_MINUTE = 20;
    private static final int SESSION_TIMEOUT_MINUTES = 30;

    // Clinic contact info
    private static final String CLINIC_PHONE = "+971-50-464-8174";
    private static final String CLINIC_WHATSAPP = "+971-50-464-8174";
    private static final String CLINIC_EMAIL = "info@aestheticwellness.ae";
    private static final String CLINIC_ADDRESS = "Marina Plaza, Dubai Marina, Dubai, UAE";

    /**
     * Main chat method - Production ready with RAG and context memory
     */
    public ChatResponse chat(ChatRequest request) {
        String sessionId = request.getSessionId() != null ? request.getSessionId() : UUID.randomUUID().toString();
        String userMessage = request.getMessage();

        log.info("📨 Chat request - SessionId: {}, Message: {}, Platform: {}",
                sessionId, userMessage,
                request.getPlatform() != null ? request.getPlatform() : "web");

        // Rate limiting check
        if (!checkRateLimit(sessionId)) {
            log.warn("⚠️ Rate limit exceeded for session: {}", sessionId);
            return ChatResponse.builder()
                    .reply("You're sending messages too quickly. Please wait a moment and try again.")
                    .sessionId(sessionId)
                    .intent("RATE_LIMIT")
                    .bookingComplete(false)
                    .build();
        }

        // Input validation
        if (userMessage == null || userMessage.trim().isEmpty()) {
            return ChatResponse.builder()
                    .reply("I didn't receive your message. Please try again.")
                    .sessionId(sessionId)
                    .intent("ERROR")
                    .bookingComplete(false)
                    .build();
        }

        // Clean and sanitize input
        userMessage = sanitizeInput(userMessage);

        // Get or create conversation context
        ConversationContext context = conversationStore.computeIfAbsent(sessionId, k -> {
            ConversationContext ctx = new ConversationContext();
            ctx.setSessionId(sessionId);
            ctx.setCreatedAt(LocalDateTime.now());
            ctx.setMessageCount(0);
            return ctx;
        });

        // Check session timeout
        if (isSessionExpired(context)) {
            conversationStore.remove(sessionId);
            context = new ConversationContext();
            context.setSessionId(sessionId);
            context.setCreatedAt(LocalDateTime.now());
            conversationStore.put(sessionId, context);
            log.info("🔄 Session expired and reset: {}", sessionId);
        }

        // Increment message count
        context.setMessageCount(context.getMessageCount() + 1);
        context.setLastActivity(LocalDateTime.now());

        // Add to conversation history
        context.addMessage(userMessage, "USER");

        // Detect intent
        String intent = detectIntent(userMessage, context);
        context.setIntent(intent);

        log.info("🎯 Detected intent: {} for session: {}", intent, sessionId);

        // Handle based on intent
        String aiReply;
        boolean bookingComplete = false;
        Long appointmentId = null;
        String appointmentNo = null;
        List<String> suggestedActions = new ArrayList<>();

        try {
            switch (intent) {
                case "BOOKING":
                    aiReply = handleBookingFlow(userMessage, context, sessionId);
                    if (context.isBookingComplete()) {
                        appointmentId = context.getAppointmentId();
                        appointmentNo = context.getAppointmentNo();
                        bookingComplete = true;
                        conversationStore.remove(sessionId);
                        suggestedActions = Arrays.asList(
                                "View My Appointment",
                                "Book Another",
                                "Contact Support"
                        );
                    } else {
                        suggestedActions = getSuggestedActionsForBooking(context);
                    }
                    break;

                case "STATUS_LOOKUP":
                    aiReply = handleAppointmentStatusLookup(userMessage, context, sessionId);
                    if (context.getStatusLookupComplete() != null && context.getStatusLookupComplete()) {
                        // Reset after showing status
                        context.setIntent(null);
                        context.setStatusLookupMobile(null);
                        context.setStatusLookupComplete(false);
                        suggestedActions = Arrays.asList(
                                "Book New Appointment",
                                "Reschedule",
                                "Cancel",
                                "Contact Support"
                        );
                    } else {
                        suggestedActions = Arrays.asList(
                                "Enter Mobile Number",
                                "Contact Support"
                        );
                    }
                    break;

                case "CONTACT":
                    aiReply = getContactInfo();
                    suggestedActions = Arrays.asList(
                            "Book Appointment",
                            "Ask About Services",
                            "Working Hours"
                    );
                    break;

                case "CANCEL":
                    aiReply = handleCancellation();
                    suggestedActions = Arrays.asList(
                            "Contact Support",
                            "Book New Appointment"
                    );
                    break;

                case "RESCHEDULE":
                    aiReply = handleReschedule();
                    suggestedActions = Arrays.asList(
                            "Contact Support",
                            "View Available Slots"
                    );
                    break;

                case "PRICING":
                    // 🧠 Use RAG for accurate pricing
                    aiReply = getAIResponseWithRAG(userMessage, context);
                    suggestedActions = Arrays.asList(
                            "Book Consultation",
                            "Ask More Questions",
                            "Contact for Details"
                    );
                    break;

                case "SERVICES":
                    // 🧠 Use RAG for accurate service info
                    aiReply = getAIResponseWithRAG(userMessage, context);
                    suggestedActions = Arrays.asList(
                            "Book Appointment",
                            "Learn More",
                            "Talk to Consultant"
                    );
                    break;

                case "GENERAL":
                default:
                    // 🧠 Use RAG for all general queries
                    aiReply = getAIResponseWithRAG(userMessage, context);
                    suggestedActions = Arrays.asList(
                            "Book Appointment",
                            "Our Services",
                            "Contact Us"
                    );
                    break;
            }

            // Add AI response to conversation history
            context.addMessage(aiReply, "AI");

        } catch (Exception e) {
            log.error("❌ Error processing chat request for session {}: {}", sessionId, e.getMessage(), e);
            aiReply = getErrorResponse();
            intent = "ERROR";
        }

        // Detect sentiment
        String sentiment = detectSentiment(userMessage);
        context.setSentiment(sentiment);

        log.info("✅ AI Response - Intent: {}, Sentiment: {}, Length: {}",
                intent, sentiment, aiReply.length());

        return ChatResponse.builder()
                .reply(aiReply)
                .sessionId(sessionId)
                .intent(intent)
                .bookingComplete(bookingComplete)
                .appointmentId(appointmentId)
                .appointmentNo(appointmentNo)
                .sentiment(sentiment)
                .suggestedActions(suggestedActions)
                .build();
    }

    /**
     * Detect user intent - ENHANCED with STATUS_LOOKUP
     */
    private String detectIntent(String message, ConversationContext context) {
        String lower = message.toLowerCase();

        // If in STATUS_LOOKUP flow, continue it
        if (context.getIntent() != null && context.getIntent().equals("STATUS_LOOKUP")) {
            return "STATUS_LOOKUP";
        }

        // If in BOOKING flow, check if user wants to switch
        if (context.getIntent() != null && context.getIntent().equals("BOOKING")) {
            if (lower.matches(".*(status|check|view|see|show|my appointment|appointment status|booked already|already booked).*") &&
                    !lower.matches(".*(book|schedule|fix|make|create|new appointment).*")) {
                log.info("🔄 User switching from BOOKING to STATUS_LOOKUP");
                context.setIntent(null);
                return "STATUS_LOOKUP";
            }

            if (lower.matches(".*(cancel|reschedule|change|modify).*")) {
                context.setIntent(null);
                return lower.contains("cancel") ? "CANCEL" : "RESCHEDULE";
            }

            if (lower.matches(".*(speak|call|talk|human|agent).*")) {
                context.setIntent(null);
                return "CONTACT";
            }

            if (!context.isBookingComplete()) {
                return "BOOKING";
            }
        }

        // Status/Inquiry keywords
        if (lower.matches(".*(status|check|view|see|show|my appointment|appointment status|booked already|already booked|find my appointment).*")) {
            return "STATUS_LOOKUP";
        }

        // Cancel/Reschedule detection
        if (lower.contains("cancel") && (lower.contains("appointment") || lower.contains("booking"))) {
            return "CANCEL";
        }
        if (lower.contains("reschedule") || (lower.contains("change") && lower.contains("appointment"))) {
            return "RESCHEDULE";
        }

        // Booking keywords
        if (lower.matches(".*(book|appointment|schedule|reserve|fix appointment|consultation|make appointment|new appointment).*")) {
            return "BOOKING";
        }

        // Contact keywords
        if (lower.matches(".*(speak|call|talk|consultant|contact|whatsapp|human|person|agent).*")) {
            return "CONTACT";
        }

        // Pricing keywords
        if (lower.matches(".*(price|cost|fee|charge|how much|pricing|expensive|cheap|afford).*")) {
            return "PRICING";
        }

        // Services keywords
        if (lower.matches(".*(service|treatment|offer|available|do you have|provide|specialize|what is|tell me about).*")) {
            return "SERVICES";
        }

        return "GENERAL";
    }

    /**
     * Handle appointment booking flow - AGGRESSIVE SMART EXTRACTION
     */
    private String handleBookingFlow(String userMessage, ConversationContext context, String sessionId) {

        // 🔥 ALWAYS try to extract from EVERY message!
        extractAllInfoFromMessage(userMessage, context);

        // Check if booking is complete after extraction
        if (isBookingComplete(context)) {
            return attemptBooking(context, sessionId);
        }

        // 🔥 BUILD DYNAMIC RESPONSE - only ask for missing fields
        StringBuilder response = new StringBuilder();

        // Check what's missing and ask accordingly
        List<String> missing = new ArrayList<>();

        if (context.getPatientName() == null) {
            missing.add("name");
        }
        if (context.getPatientMobile() == null) {
            missing.add("mobile number");
        }
        if (context.getBranch() == null) {
            missing.add("branch");
        }
        if (context.getDepartment() == null) {
            missing.add("treatment");
        }
        if (context.getAppointmentDate() == null) {
            missing.add("date");
        }
        if (context.getStartTime() == null) {
            missing.add("time");
        }

        // If first message in booking, show what we collected
        if (context.getMessageCount() <= 2 && missing.size() < 6) {
            response.append("Great! Let me help you book an appointment. 😊\n\n");
            response.append("📋 **What I have:**\n");

            if (context.getPatientName() != null) {
                response.append("✅ Name: ").append(context.getPatientName()).append("\n");
            }
            if (context.getPatientMobile() != null) {
                response.append("✅ Mobile: ").append(formatPhoneNumber(context.getPatientMobile())).append("\n");
            }
            if (context.getBranch() != null) {
                response.append("✅ Branch: ").append(context.getBranch()).append("\n");
            }
            if (context.getDepartment() != null) {
                response.append("✅ Treatment: ").append(context.getDepartment()).append("\n");
            }
            if (context.getAppointmentDate() != null) {
                response.append("✅ Date: ").append(context.getAppointmentDate()).append("\n");
            }
            if (context.getStartTime() != null) {
                response.append("✅ Time: ").append(context.getStartTime()).append("\n");
            }

            if (!missing.isEmpty()) {
                response.append("\n❓ **Still need:**\n");
                for (String item : missing) {
                    response.append("• ").append(item).append("\n");
                }
                response.append("\nPlease provide the missing information.");
            }

            return response.toString();
        }

        // Ask for first missing field
        if (context.getPatientName() == null) {
            return "May I have your full name, please? 😊";
        }

        if (context.getPatientMobile() == null) {
            return String.format("Thank you, %s! 👋\n\nWhat's your Dubai/UAE mobile number?",
                    context.getPatientName());
        }

        if (context.getBranch() == null) {
            return String.format("Got it! 📱\n\nWhich branch would you like to visit?\n\n" +
                    "🏢 Available Branches:\n" +
                    "• Marina\n" +
                    "• Downtown\n" +
                    "• Mall of Emirates\n" +
                    "• JBR");
        }

        if (context.getDepartment() == null) {
            return String.format("Perfect! 🏥 %s Branch\n\n" +
                    "Which treatment are you interested in?\n\n" +
                    "🌟 Popular Treatments:\n" +
                    "• Physiotherapy\n" +
                    "• Weight Loss Program\n" +
                    "• Fat Freezing\n" +
                    "• DNA/Gut Testing\n" +
                    "• Anti-Aging", context.getBranch());
        }

        if (context.getAppointmentDate() == null) {
            return "Great! 📅\n\nWhat date would you prefer?\n\n" +
                    "(e.g., tomorrow, 2026-02-20, next Monday)";
        }

        if (context.getStartTime() == null) {
            LocalTime time = parseTime(userMessage);
            if (time != null) {
                // Validate business hours
                if (time.isBefore(LocalTime.of(9, 0)) || time.isAfter(LocalTime.of(20, 0))) {
                    return "⚠️ We're open from 9:00 AM to 8:00 PM.\n\n" +
                            "Please choose a time within our working hours.";
                }

                context.setStartTime(time);
                context.setEndTime(time.plusMinutes(30));

                // Try booking now
                if (isBookingComplete(context)) {
                    return attemptBooking(context, sessionId);
                }
            }

            String formattedDate = context.getAppointmentDate()
                    .format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy"));
            return String.format("Perfect! 📅 %s\n\n" +
                    "What time works best for you?\n\n" +
                    "⏰ Available slots:\n" +
                    "• Morning (10:00 AM)\n" +
                    "• Afternoon (2:00 PM)\n" +
                    "• Evening (5:00 PM)", formattedDate);
        }

        return "Something went wrong. Let's start over!\n\nType 'book appointment' to begin. 😊";
    }

    /**
     * Handle appointment status lookup - REAL DATABASE QUERY
     */
    private String handleAppointmentStatusLookup(String userMessage, ConversationContext context, String sessionId) {

        // Step 1: Get mobile number
        if (context.getStatusLookupMobile() == null) {
            // Try to extract mobile from message
            String mobile = extractMobileNumber(userMessage);

            if (mobile != null) {
                context.setStatusLookupMobile(mobile);
                // Continue to lookup
            } else {
                // Ask for mobile
                return """
                       📋 **Check Your Appointment Status**
                       
                       Please provide your mobile number to look up your appointments.
                       
                       ✅ Valid formats:
                       • 971504648174 (with country code)
                       • 0504648174 (local format)
                       • 504648174
                       
                       🌍 Don't have a Dubai number?
                       💬 Contact us on WhatsApp: +971-50-464-8174
                       
                       What's your mobile number? 😊
                       """;
            }
        }

        // Step 2: Query database
        String mobile = context.getStatusLookupMobile();

        try {
            List<Appointment> appointments = appointmentService.findAppointmentsByMobile(mobile);

            if (appointments.isEmpty()) {
                context.setStatusLookupComplete(true);
                return String.format("""
                       ❌ **No Appointments Found**
                       
                       We couldn't find any appointments for mobile number: %s
                       
                       **Possible reasons:**
                       • No appointments booked yet
                       • Different mobile number was used
                       • Appointments were cancelled
                       
                       **What you can do:**
                       • Try a different mobile number
                       • Book a new appointment - say "book appointment"
                       • Contact us: %s
                       
                       Would you like to book a new appointment? 😊
                       """,
                        formatPhoneNumber(mobile),
                        CLINIC_WHATSAPP
                );
            }

            // Found appointments - format response
            StringBuilder response = new StringBuilder();
            response.append(String.format("✅ **Found %d Appointment%s**\n\n",
                    appointments.size(),
                    appointments.size() > 1 ? "s" : ""));
            response.append(String.format("📱 Mobile: %s\n\n", formatPhoneNumber(mobile)));
            response.append("━━━━━━━━━━━━━━━━━━━━━━━━\n\n");

            for (int i = 0; i < Math.min(appointments.size(), 5); i++) {
                Appointment apt = appointments.get(i);

                String status = apt.getStatus() != null ? apt.getStatus().toString() : "PENDING";
                String statusEmoji = switch (status) {
                    case "BOOKED" -> "✅";
                    case "CONFIRMED" -> "✅";
                    case "COMPLETED" -> "✔️";
                    case "CANCELLED" -> "❌";
                    default -> "⏳";
                };

                String formattedDate = apt.getAppointmentDate() != null
                        ? apt.getAppointmentDate().format(DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy"))
                        : "N/A";

                String formattedTime = apt.getStartTime() != null
                        ? apt.getStartTime().format(DateTimeFormatter.ofPattern("h:mm a"))
                        : "N/A";

                response.append(String.format("""
                       **Appointment %d:**
                       🎫 Number: %s
                       %s Status: %s
                       👤 Patient: %s
                       🏥 Branch: %s
                       🏢 Treatment: %s
                       📅 Date: %s
                       ⏰ Time: %s
                       
                       """,
                        i + 1,
                        apt.getAppointmentNo() != null ? apt.getAppointmentNo() : "N/A",
                        statusEmoji,
                        status,
                        apt.getPatientName() != null ? apt.getPatientName() : "N/A",
                        apt.getBranch() != null ? apt.getBranch() : "N/A",
                        apt.getDepartment() != null ? apt.getDepartment() : "N/A",
                        formattedDate,
                        formattedTime
                ));

                if (i < appointments.size() - 1) {
                    response.append("━━━━━━━━━━━━━━━━━━━━━━━━\n\n");
                }
            }

            if (appointments.size() > 5) {
                response.append(String.format("\n📌 Showing 5 of %d appointments.\n", appointments.size()));
            }

            response.append(String.format("""
                   
                   **Need Help?**
                   📞 Call: %s
                   💬 WhatsApp: %s
                   
                   **What you can do:**
                   • Book new appointment - say "book appointment"
                   • Reschedule - say "reschedule"
                   • Cancel - say "cancel appointment"
                   
                   How can I assist you further? 😊
                   """,
                    CLINIC_PHONE,
                    CLINIC_WHATSAPP
            ));

            context.setStatusLookupComplete(true);
            return response.toString();

        } catch (Exception e) {
            log.error("❌ Error looking up appointments: {}", e.getMessage(), e);
            context.setStatusLookupComplete(true);

            return String.format("""
                   ⚠️ **Error Checking Status**
                   
                   We encountered an error while looking up your appointments.
                   
                   Please contact us directly:
                   📞 Phone: %s
                   💬 WhatsApp: %s
                   
                   We apologize for the inconvenience! 🙏
                   """,
                    CLINIC_PHONE,
                    CLINIC_WHATSAPP
            );
        }
    }

    /**
     * Attempt to save appointment
     */
    private String attemptBooking(ConversationContext context, String sessionId) {
        Long appointmentId = saveAppointment(context);

        if (appointmentId != null) {
            context.setBookingComplete(true);
            context.setAppointmentId(appointmentId);
            return formatConfirmationMessage(context);
        } else {
            String errorMsg = context.getErrorMessage() != null
                    ? context.getErrorMessage()
                    : "Unable to book appointment";

            conversationStore.remove(sessionId);

            return String.format("""
                   ❌ %s
                   
                   Please try again or contact us:
                   📞 Phone: %s
                   💬 WhatsApp: %s
                   
                   We're here to help! 😊
                   """, errorMsg, CLINIC_PHONE, CLINIC_WHATSAPP);
        }
    }

    /**
     * Extract ALL information from message with COMPREHENSIVE logging
     */
    private void extractAllInfoFromMessage(String message, ConversationContext context) {

        log.info("🔍 SMART EXTRACTION starting for: '{}'", message);

        // Extract Name
        if (context.getPatientName() == null) {
            String name = extractName(message);
            if (name != null) {
                context.setPatientName(name);
                log.info("✅ [1/6] Extracted NAME: {}", name);
            } else {
                log.warn("⚠️ [1/6] Could not extract name");
            }
        }

        // Extract Mobile
        if (context.getPatientMobile() == null) {
            String mobile = extractMobileNumber(message);
            if (mobile != null) {
                context.setPatientMobile(mobile);
                log.info("✅ [2/6] Extracted MOBILE: {}", mobile);
            } else {
                log.warn("⚠️ [2/6] Could not extract mobile");
            }
        }

        // Extract Branch
        if (context.getBranch() == null) {
            String branch = extractBranch(message);
            if (branch != null) {
                context.setBranch(branch);
                log.info("✅ [3/6] Extracted BRANCH: {}", branch);
            } else {
                log.warn("⚠️ [3/6] Could not extract branch");
            }
        }

        // Extract Department
        if (context.getDepartment() == null) {
            String dept = extractDepartment(message);
            if (dept != null) {
                context.setDepartment(dept);
                log.info("✅ [4/6] Extracted DEPARTMENT: {}", dept);
            } else {
                log.warn("⚠️ [4/6] Could not extract department");
            }
        }

        // Extract Date
        if (context.getAppointmentDate() == null) {
            LocalDate date = parseDate(message);
            if (date != null && !date.isBefore(LocalDate.now())) {
                context.setAppointmentDate(date);
                log.info("✅ [5/6] Extracted DATE: {}", date);
            } else {
                log.warn("⚠️ [5/6] Could not extract valid date");
            }
        }

        // Extract Time
        if (context.getStartTime() == null) {
            LocalTime time = parseTime(message);
            if (time != null) {
                context.setStartTime(time);
                context.setEndTime(time.plusMinutes(30));
                log.info("✅ [6/6] Extracted TIME: {}", time);
            } else {
                log.warn("⚠️ [6/6] Could not extract time");
            }
        }

        // Summary
        log.info("📊 EXTRACTION SUMMARY - Complete: {}, Name: {}, Mobile: {}, Branch: {}, Dept: {}, Date: {}, Time: {}",
                isBookingComplete(context),
                context.getPatientName() != null ? "✓" : "✗",
                context.getPatientMobile() != null ? "✓" : "✗",
                context.getBranch() != null ? "✓" : "✗",
                context.getDepartment() != null ? "✓" : "✗",
                context.getAppointmentDate() != null ? "✓" : "✗",
                context.getStartTime() != null ? "✓" : "✗"
        );
    }

    /**
     * Extract name from message
     */
    private String extractName(String message) {
        String lower = message.toLowerCase();

        // Pattern: "name is X" or "name: X"
        Pattern namePattern = Pattern.compile("(?:name is|name:)\\s+([a-zA-Z\\s]+)", Pattern.CASE_INSENSITIVE);
        Matcher matcher = namePattern.matcher(message);
        if (matcher.find()) {
            String name = matcher.group(1).trim().split("[,]")[0];
            if (name.length() >= 2) return capitalizeName(name);
        }

        // Pattern: "I'm X" or "I am X"
        Pattern imPattern = Pattern.compile("(?:i'm|i am)\\s+([a-zA-Z\\s]+)", Pattern.CASE_INSENSITIVE);
        matcher = imPattern.matcher(message);
        if (matcher.find()) {
            String name = matcher.group(1).trim().split("[,]")[0];
            if (name.length() >= 2) return capitalizeName(name);
        }

        // First capitalized word (likely a name)
        String[] words = message.trim().split("\\s+");
        if (words.length > 0 && words[0].matches("[A-Z][a-z]+")) {
            return capitalizeName(words[0]);
        }

        return null;
    }

    /**
     * Extract UAE mobile number using REGEX PATTERNS
     */
    private String extractMobileNumber(String text) {
        log.info("📱 Attempting to extract mobile from: '{}'", text);

        // Pattern 1: Find 971XXXXXXXXX (12 digits)
        Pattern pattern971 = Pattern.compile("\\b(971[0-9]{9})\\b");
        Matcher matcher = pattern971.matcher(text);
        if (matcher.find()) {
            String number = matcher.group(1);
            log.info("✅ Found UAE number with 971 prefix: {}", number);
            return number;
        }

        // Pattern 2: Find 05XXXXXXXX (10 digits starting with 05)
        Pattern pattern05 = Pattern.compile("\\b(05[0-9]{8})\\b");
        matcher = pattern05.matcher(text);
        if (matcher.find()) {
            String localNumber = matcher.group(1);
            String international = "971" + localNumber.substring(1);
            log.info("✅ Found UAE local number {}, converted to: {}", localNumber, international);
            return international;
        }

        // Pattern 3: Find 5XXXXXXXX (9 digits starting with 5)
        Pattern pattern5 = Pattern.compile("(?:number|mobile|phone)[:\\s]+(5[0-9]{8})\\b", Pattern.CASE_INSENSITIVE);
        matcher = pattern5.matcher(text);
        if (matcher.find()) {
            String localNumber = matcher.group(1);
            String international = "971" + localNumber;
            log.info("✅ Found UAE local number {}, converted to: {}", localNumber, international);
            return international;
        }

        // Fallback: Extract all digits and check for 971 pattern
        String digits = text.replaceAll("[^0-9]", "");
        log.info("📊 All digits found: '{}' (length: {})", digits, digits.length());

        if (digits.contains("971") && digits.length() >= 12) {
            Pattern fallbackPattern = Pattern.compile("(971[0-9]{9})");
            Matcher fallbackMatcher = fallbackPattern.matcher(digits);
            if (fallbackMatcher.find()) {
                String number = fallbackMatcher.group(1);
                log.info("✅ Extracted UAE number from digits: {}", number);
                return number;
            }
        }

        log.warn("❌ Could not extract valid UAE mobile number from: '{}'", text);
        return null;
    }

    /**
     * Extract branch from message - AGGRESSIVE VERSION
     */
    private String extractBranch(String message) {
        String upper = message.toUpperCase();

        // Branch keywords - check ANYWHERE in message
        String[] branchKeywords = {
                "MARINA", "DOWNTOWN", "MALL OF EMIRATES", "MOE",
                "JBR", "JUMEIRAH", "DEIRA", "BUSINESS BAY"
        };

        for (String keyword : branchKeywords) {
            if (upper.contains(keyword)) {
                log.info("✅ Found branch keyword: {}", keyword);
                return keyword.replace("MOE", "MALL OF EMIRATES");
            }
        }

        // Pattern: "branch X"
        if (upper.contains("BRANCH")) {
            String[] parts = upper.split("BRANCH[:\\s]+");
            if (parts.length > 1) {
                String branch = parts[1].trim().split("[,\\s]")[0];
                if (branch.length() > 2) {
                    log.info("✅ Extracted branch from pattern: {}", branch);
                    return branch;
                }
            }
        }

        // Check last few words - often branch is at the end
        String[] words = upper.split("\\s+");
        for (int i = words.length - 1; i >= Math.max(0, words.length - 5); i--) {
            for (String keyword : branchKeywords) {
                if (words[i].contains(keyword)) {
                    log.info("✅ Found branch in word {}: {}", i, keyword);
                    return keyword.replace("MOE", "MALL OF EMIRATES");
                }
            }
        }

        return null;
    }

    /**
     * Extract department/treatment - ENHANCED
     */
    private String extractDepartment(String message) {
        String upper = message.toUpperCase();

        Map<String, String[]> deptKeywords = new HashMap<>();
        deptKeywords.put("PHYSIOTHERAPY", new String[]{"PHYSIO", "PHYSIOTHERAPY", "PHYSICAL THERAPY", "REHABILITATION"});
        deptKeywords.put("DNA TESTING", new String[]{"DNA", "GENETIC", "GENE TEST"});
        deptKeywords.put("GUT TESTING", new String[]{"GUT", "MICROBIOME", "DIGESTIVE"});
        deptKeywords.put("AYURVEDA", new String[]{"AYURVEDA", "AYURVEDIC", "HOLISTIC"});
        deptKeywords.put("FAT FREEZING", new String[]{"FAT FREEZING", "CRYOLIPOLYSIS", "COOLSCULPTING", "BODY CONTOURING"});
        deptKeywords.put("WEIGHT LOSS", new String[]{"WEIGHT LOSS", "LOSE WEIGHT", "SLIMMING", "SLIM"});
        deptKeywords.put("DIET PLAN", new String[]{"DIET", "NUTRITION", "MEAL PLAN"});
        deptKeywords.put("ANTI-AGING", new String[]{"ANTI-AGING", "ANTI AGING", "SKIN REJUVENATION", "BOTOX", "FILLER"});
        deptKeywords.put("YOGA", new String[]{"YOGA", "MEDITATION", "MINDFULNESS"});
        deptKeywords.put("FITNESS", new String[]{"FITNESS", "GYM", "TRAINING", "WORKOUT"});

        for (Map.Entry<String, String[]> entry : deptKeywords.entrySet()) {
            for (String keyword : entry.getValue()) {
                if (upper.contains(keyword)) {
                    log.info("✅ Found treatment keyword: {} -> {}", keyword, entry.getKey());
                    return entry.getKey();
                }
            }
        }

        if (upper.contains("DEPARTMENT") || upper.contains("TREATMENT")) {
            String[] parts = upper.split("(DEPARTMENT|TREATMENT)[:\\s]+");
            if (parts.length > 1) {
                String dept = parts[1].trim().split("[,\\s]")[0];
                if (dept.length() > 2) return dept;
            }
        }

        return null;
    }

    /**
     * Parse date with ALL MISSPELLINGS - COMPLETE VERSION
     */
    private LocalDate parseDate(String text) {
        String lower = text.toLowerCase().trim();

        log.info("📅 Parsing date from: '{}'", text);

        // Tomorrow - ALL POSSIBLE MISSPELLINGS
        if (lower.matches(".*(tomorrow|tommorrow|tomarrow|tommorow|tomarow|tomorow|tmrw|2moro|2morrow|tmr).*")) {
            LocalDate date = LocalDate.now().plusDays(1);
            log.info("✅ Detected 'tomorrow': {}", date);
            return date;
        }

        // Today
        if (lower.matches(".*(today|2day|tday).*")) {
            LocalDate date = LocalDate.now();
            log.info("✅ Detected 'today': {}", date);
            return date;
        }

        // Day after tomorrow
        if (lower.matches(".*(day after tomorrow|overmorrow|day after|after tomorrow).*")) {
            LocalDate date = LocalDate.now().plusDays(2);
            log.info("✅ Detected 'day after tomorrow': {}", date);
            return date;
        }

        // This week / next week
        if (lower.contains("this week")) {
            LocalDate date = LocalDate.now().plusDays(3);
            log.info("✅ Detected 'this week': {}", date);
            return date;
        }
        if (lower.contains("next week")) {
            LocalDate date = LocalDate.now().plusWeeks(1);
            log.info("✅ Detected 'next week': {}", date);
            return date;
        }

        // Specific days of week
        Map<String, Integer> daysMap = new HashMap<>();
        daysMap.put("monday", 1);
        daysMap.put("tuesday", 2);
        daysMap.put("wednesday", 3);
        daysMap.put("thursday", 4);
        daysMap.put("friday", 5);
        daysMap.put("saturday", 6);
        daysMap.put("sunday", 7);

        for (Map.Entry<String, Integer> entry : daysMap.entrySet()) {
            if (lower.contains("next " + entry.getKey()) || lower.contains(entry.getKey())) {
                LocalDate date = getNextDayOfWeek(entry.getValue());
                log.info("✅ Detected '{}': {}", entry.getKey(), date);
                return date;
            }
        }

        // ISO format: YYYY-MM-DD
        Pattern isoPattern = Pattern.compile("(\\d{4})-(\\d{2})-(\\d{2})");
        Matcher matcher = isoPattern.matcher(text);
        if (matcher.find()) {
            try {
                LocalDate date = LocalDate.parse(matcher.group(0), DateTimeFormatter.ISO_LOCAL_DATE);
                log.info("✅ Parsed ISO date: {}", date);
                return date;
            } catch (DateTimeParseException e) {
                log.warn("Failed to parse ISO date: {}", matcher.group(0));
            }
        }

        // DD/MM/YYYY or DD-MM-YYYY
        Pattern datePattern = Pattern.compile("(\\d{1,2})[/-](\\d{1,2})[/-](\\d{4})");
        matcher = datePattern.matcher(text);
        if (matcher.find()) {
            try {
                int day = Integer.parseInt(matcher.group(1));
                int month = Integer.parseInt(matcher.group(2));
                int year = Integer.parseInt(matcher.group(3));
                LocalDate date = LocalDate.of(year, month, day);
                log.info("✅ Parsed formatted date: {}", date);
                return date;
            } catch (Exception e) {
                log.warn("Failed to parse formatted date: {}", text);
            }
        }

        // Relative dates: "in 2 days"
        Pattern relativePattern = Pattern.compile("in\\s+(\\d+)\\s+days?", Pattern.CASE_INSENSITIVE);
        matcher = relativePattern.matcher(text);
        if (matcher.find()) {
            int days = Integer.parseInt(matcher.group(1));
            LocalDate date = LocalDate.now().plusDays(days);
            log.info("✅ Parsed relative date (in {} days): {}", days, date);
            return date;
        }

        log.warn("❌ Could not parse date from: '{}'", text);
        return null;
    }

    /**
     * Get next occurrence of day of week
     */
    private LocalDate getNextDayOfWeek(int targetDay) {
        LocalDate today = LocalDate.now();
        int currentDay = today.getDayOfWeek().getValue();
        int daysToAdd = (targetDay - currentDay + 7) % 7;
        if (daysToAdd == 0) daysToAdd = 7;
        return today.plusDays(daysToAdd);
    }

    /**
     * Parse time with FUZZY MATCHING
     */
    private LocalTime parseTime(String text) {
        String lower = text.toLowerCase().trim();

        log.info("⏰ Parsing time from: '{}'", text);

        // Natural language with misspellings
        if (lower.matches(".*(morning|mornin|mrng|10\\s*am).*")) {
            log.info("✅ Detected 'morning': 10:00");
            return LocalTime.of(10, 0);
        }
        if (lower.matches(".*(afternoon|noon|after noon|2\\s*pm|14:00).*")) {
            log.info("✅ Detected 'afternoon': 14:00");
            return LocalTime.of(14, 0);
        }
        if (lower.matches(".*(evening|evenin|evning|5\\s*pm|17:00).*")) {
            log.info("✅ Detected 'evening': 17:00");
            return LocalTime.of(17, 0);
        }
        if (lower.matches(".*(noon|midday|12\\s*pm).*")) {
            log.info("✅ Detected 'noon': 12:00");
            return LocalTime.of(12, 0);
        }

        // HH:MM format (24-hour)
        Pattern time24 = Pattern.compile("(\\d{1,2})\\s*:\\s*(\\d{2})");
        Matcher matcher = time24.matcher(text);
        if (matcher.find()) {
            try {
                int hour = Integer.parseInt(matcher.group(1));
                int minute = Integer.parseInt(matcher.group(2));
                if (hour >= 0 && hour < 24 && minute >= 0 && minute < 60) {
                    LocalTime time = LocalTime.of(hour, minute);
                    log.info("✅ Parsed 24-hour time: {}", time);
                    return time;
                }
            } catch (Exception e) {
                log.warn("Failed to parse 24-hour time: {}", text);
            }
        }

        // 12-hour with AM/PM
        Pattern time12 = Pattern.compile("(\\d{1,2})(?:\\s*:\\s*(\\d{2}))?\\s*([ap]m?)", Pattern.CASE_INSENSITIVE);
        matcher = time12.matcher(text);
        if (matcher.find()) {
            try {
                int hour = Integer.parseInt(matcher.group(1));
                int minute = matcher.group(2) != null ? Integer.parseInt(matcher.group(2)) : 0;
                String ampm = matcher.group(3).toLowerCase();

                if (hour >= 1 && hour <= 12 && minute >= 0 && minute < 60) {
                    if (hour == 12) hour = 0;
                    if (ampm.startsWith("p")) hour += 12;

                    LocalTime time = LocalTime.of(hour, minute);
                    log.info("✅ Parsed 12-hour time: {}", time);
                    return time;
                }
            } catch (Exception e) {
                log.warn("Failed to parse 12-hour time: {}", text);
            }
        }

        log.warn("❌ Could not parse time from: '{}'", text);
        return null;
    }

    /**
     * Check if all required fields are filled
     */
    private boolean isBookingComplete(ConversationContext context) {
        return context.getPatientName() != null &&
                context.getPatientMobile() != null &&
                context.getBranch() != null &&
                context.getDepartment() != null &&
                context.getAppointmentDate() != null &&
                context.getStartTime() != null;
    }

    /**
     * Save appointment via service
     */
    private Long saveAppointment(ConversationContext context) {
        try {
            Appointment saved = appointmentService.createAppointmentFromChatbot(
                    context.getPatientName(),
                    context.getPatientMobile(),
                    context.getAppointmentDate(),
                    context.getStartTime(),
                    context.getBranch(),
                    context.getDepartment()
            );

            context.setAppointmentNo(saved.getAppointmentNo());
            log.info("✅ Appointment saved - ID: {}, No: {}", saved.getId(), saved.getAppointmentNo());
            return saved.getId();

        } catch (RuntimeException e) {
            log.error("❌ Booking failed: {}", e.getMessage());
            context.setErrorMessage(e.getMessage());
            return null;
        } catch (Exception e) {
            log.error("❌ Unexpected error during booking", e);
            context.setErrorMessage("System error occurred. Please contact support.");
            return null;
        }
    }

    /**
     * Format confirmation message
     */
    private String formatConfirmationMessage(ConversationContext context) {
        String formattedDate = context.getAppointmentDate()
                .format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy"));
        String formattedTime = context.getStartTime()
                .format(DateTimeFormatter.ofPattern("h:mm a"));

        return String.format("""
                ✅ **Appointment Confirmed!**
                
                📋 **Booking Details:**
                🎫 Appointment No: %s
                👤 Name: %s
                📱 Mobile: %s
                🏥 Branch: %s
                🏢 Treatment: %s
                📅 Date: %s
                ⏰ Time: %s
                
                📧 Confirmation sent to your mobile!
                
                💡 **What's Next?**
                • Arrive 10 minutes early
                • Bring ID and medical records (if any)
                • Wear comfortable clothing
                
                📞 Need to reschedule? Contact us:
                WhatsApp: %s
                Phone: %s
                
                Looking forward to seeing you! 🌟
                """,
                context.getAppointmentNo(),
                context.getPatientName(),
                formatPhoneNumber(context.getPatientMobile()),
                context.getBranch(),
                context.getDepartment(),
                formattedDate,
                formattedTime,
                CLINIC_WHATSAPP,
                CLINIC_PHONE
        );
    }

    /**
     * Get contact information
     */
    private String getContactInfo() {
        return String.format("""
                📞 **Contact Our Wellness Team**
                
                ☎️ Phone: %s
                💬 WhatsApp: %s
                📧 Email: %s
                📍 Address: %s
                
                🕒 **Working Hours:**
                Monday - Friday: 9:00 AM - 8:00 PM
                Saturday: 9:00 AM - 6:00 PM
                Sunday: Closed
                
                🚨 Emergency: %s
                
                We're here to guide your wellness journey! 🌟
                
                Would you like to book an appointment?
                """,
                CLINIC_PHONE,
                CLINIC_WHATSAPP,
                CLINIC_EMAIL,
                CLINIC_ADDRESS,
                CLINIC_PHONE
        );
    }

    /**
     * Handle cancellation request
     */
    private String handleCancellation() {
        return String.format("""
                📋 **Cancel Appointment**
                
                To cancel your appointment, please contact us directly:
                
                💬 WhatsApp: %s
                ☎️ Phone: %s
                
                Please provide your:
                • Appointment number
                • Name
                • Mobile number
                
                ⚠️ Cancellations must be made 24 hours in advance.
                
                We're here to help! 😊
                """,
                CLINIC_WHATSAPP,
                CLINIC_PHONE
        );
    }

    /**
     * Handle reschedule request
     */
    private String handleReschedule() {
        return String.format("""
                📅 **Reschedule Appointment**
                
                To reschedule your appointment, please contact us:
                
                💬 WhatsApp: %s
                ☎️ Phone: %s
                
                Please provide your:
                • Current appointment number
                • Preferred new date & time
                
                Our team will confirm availability! ✅
                """,
                CLINIC_WHATSAPP,
                CLINIC_PHONE
        );
    }

    /**
     * 🧠 Get AI-powered response with RAG (Production-Ready)
     */
    private String getAIResponseWithRAG(String userMessage, ConversationContext context) {
        try {
            ChatClient chatClient = chatClientBuilder.build();

            // 🧠 GET RAG CONTEXT FROM KNOWLEDGE BASE
            String ragContext = ragService.getContextForQuery(userMessage);

            // Build conversation history
            StringBuilder conversationHistory = new StringBuilder();
            List<String[]> recentMessages = context.getConversationHistory();
            if (recentMessages.size() > 1) {
                conversationHistory.append("\nRecent conversation:\n");
                for (int i = Math.max(0, recentMessages.size() - 5); i < recentMessages.size(); i++) {
                    String[] msg = recentMessages.get(i);
                    conversationHistory.append(msg[0]).append(": ").append(msg[1]).append("\n");
                }
            }

            String systemPrompt = String.format("""
                    You are Maya, a friendly and expert wellness consultant for Premium Aesthetic & Wellness Clinic in Dubai.
                    
                    **Clinic Information:**
                    Name: Premium Aesthetic & Wellness Clinic
                    Location: %s
                    Phone: %s
                    WhatsApp: %s
                    Email: %s
                    
                    %s
                    
                    **IMPORTANT INSTRUCTIONS:**
                    - Use the knowledge base information above to answer questions with EXACT details
                    - When pricing is provided in knowledge base, state it confidently (e.g., "AED 500-1500")
                    - When treatment details are in knowledge base, cite them accurately
                    - If information is NOT in knowledge base, say "Let me connect you with our specialist for detailed information"
                    - Keep responses concise (3-4 sentences maximum)
                    - Always end by offering to book appointment or answer more questions
                    - Never make up prices or treatment details
                    - Never diagnose or give medical advice, always recommend consultation
                    - Be warm, professional, and enthusiastic about wellness
                    
                    **Response Format:**
                    1. Answer the question using knowledge base facts
                    2. Add relevant benefits or outcomes
                    3. End with call-to-action (book appointment or ask more)
                    
                    %s
                    
                    Respond naturally as Maya, using the knowledge base information above.
                    """,
                    CLINIC_ADDRESS,
                    CLINIC_PHONE,
                    CLINIC_WHATSAPP,
                    CLINIC_EMAIL,
                    ragContext,
                    conversationHistory.toString()
            );

            return chatClient.prompt()
                    .system(systemPrompt)
                    .user(userMessage)
                    .call()
                    .content();

        } catch (Exception e) {
            log.error("❌ OpenAI API error: {}", e.getMessage(), e);
            return getErrorResponse();
        }
    }

    /**
     * Get error response
     */
    private String getErrorResponse() {
        return String.format("""
                ⚠️ I'm having trouble connecting right now.
                
                Please contact us directly:
                📞 Phone: %s
                💬 WhatsApp: %s
                
                We're here to help! 😊
                """,
                CLINIC_PHONE,
                CLINIC_WHATSAPP
        );
    }

    /**
     * Get suggested actions based on context
     */
    private List<String> getSuggestedActionsForBooking(ConversationContext context) {
        List<String> actions = new ArrayList<>();

        if (context.getPatientName() == null) {
            actions.add("Provide Name");
        } else if (context.getPatientMobile() == null) {
            actions.add("Provide Mobile");
        } else if (context.getBranch() == null) {
            actions.add("Marina Branch");
            actions.add("Downtown Branch");
        } else if (context.getDepartment() == null) {
            actions.add("Physiotherapy");
            actions.add("Weight Loss");
        } else if (context.getAppointmentDate() == null) {
            actions.add("Tomorrow");
            actions.add("Next Week");
        } else if (context.getStartTime() == null) {
            actions.add("Morning (10 AM)");
            actions.add("Afternoon (2 PM)");
        }

        actions.add("Contact Support");
        return actions;
    }

    /**
     * Detect sentiment
     */
    private String detectSentiment(String message) {
        String lower = message.toLowerCase();

        if (lower.matches(".*(thank|thanks|great|excellent|perfect|happy|love|wonderful|amazing).*")) {
            return "POSITIVE";
        }

        if (lower.matches(".*(angry|frustrated|upset|disappointed|bad|terrible|awful|hate|worst).*")) {
            return "NEGATIVE";
        }

        return "NEUTRAL";
    }

    /**
     * Rate limiting check
     */
    private boolean checkRateLimit(String sessionId) {
        SessionRateLimit limit = rateLimitStore.computeIfAbsent(sessionId, k -> new SessionRateLimit());

        limit.getTimestamps().removeIf(time ->
                time.isBefore(LocalDateTime.now().minusMinutes(1))
        );

        if (limit.getTimestamps().size() >= MAX_REQUESTS_PER_MINUTE) {
            return false;
        }

        limit.getTimestamps().add(LocalDateTime.now());
        return true;
    }

    /**
     * Check if session is expired
     */
    private boolean isSessionExpired(ConversationContext context) {
        if (context.getLastActivity() == null) {
            return true;
        }
        return context.getLastActivity()
                .isBefore(LocalDateTime.now().minusMinutes(SESSION_TIMEOUT_MINUTES));
    }

    /**
     * Sanitize user input
     */
    private String sanitizeInput(String input) {
        if (input == null) return "";

        input = input.trim().replaceAll("\\s+", " ");
        input = input.replaceAll("[<>\"']", "");

        if (input.length() > 1000) {
            input = input.substring(0, 1000);
        }

        return input;
    }

    /**
     * Format phone number for display
     */
    private String formatPhoneNumber(String mobile) {
        if (mobile.startsWith("971") && mobile.length() == 12) {
            return String.format("+971 %s %s %s",
                    mobile.substring(3, 5),
                    mobile.substring(5, 8),
                    mobile.substring(8));
        }
        return mobile;
    }

    /**
     * Capitalize name properly
     */
    private String capitalizeName(String name) {
        if (name == null || name.isEmpty()) return name;

        String[] words = name.toLowerCase().split("\\s+");
        StringBuilder capitalized = new StringBuilder();

        for (String word : words) {
            if (word.length() > 0) {
                capitalized.append(Character.toUpperCase(word.charAt(0)))
                        .append(word.substring(1))
                        .append(" ");
            }
        }

        return capitalized.toString().trim();
    }

    /**
     * Conversation Context - Enhanced with ALL features
     */
    @lombok.Data
    private static class ConversationContext {
        private String sessionId;
        private String intent;
        private String patientName;
        private String patientMobile;
        private String branch;
        private String department;
        private LocalDate appointmentDate;
        private LocalTime startTime;
        private LocalTime endTime;
        private boolean bookingComplete;
        private String errorMessage;
        private Long appointmentId;
        private String appointmentNo;

        // Analytics & Context
        private LocalDateTime createdAt;
        private LocalDateTime lastActivity;
        private int messageCount;
        private String sentiment;
        private List<String[]> conversationHistory = new ArrayList<>();

        // Status lookup fields
        private String statusLookupMobile;
        private Boolean statusLookupComplete;

        public void addMessage(String message, String role) {
            conversationHistory.add(new String[]{role, message});
            if (conversationHistory.size() > 20) {
                conversationHistory.remove(0);
            }
        }
    }

    /**
     * Rate Limit Tracker
     */
    @lombok.Data
    private static class SessionRateLimit {
        private List<LocalDateTime> timestamps = new ArrayList<>();
    }
}