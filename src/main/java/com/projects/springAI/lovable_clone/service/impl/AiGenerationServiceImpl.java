package com.projects.springAI.lovable_clone.service.impl;

import com.projects.springAI.lovable_clone.dto.chat.StreamResponse;
import com.projects.springAI.lovable_clone.entity.*;
import com.projects.springAI.lovable_clone.enums.ChatEventType;
import com.projects.springAI.lovable_clone.enums.MessageRole;
import com.projects.springAI.lovable_clone.error.ResourceNotFoundException;
import com.projects.springAI.lovable_clone.llm.LlmResponseParser;
import com.projects.springAI.lovable_clone.llm.PromptUtils;
import com.projects.springAI.lovable_clone.llm.advisors.FileTreeContextAdvisor;
import com.projects.springAI.lovable_clone.llm.tools.CodeGenerationTools;
import com.projects.springAI.lovable_clone.repository.*;
import com.projects.springAI.lovable_clone.security.AuthUtil;
import com.projects.springAI.lovable_clone.service.AiGenerationService;
import com.projects.springAI.lovable_clone.service.ProjectFileService;
import com.projects.springAI.lovable_clone.service.UsageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class AiGenerationServiceImpl implements AiGenerationService {
    private final ChatClient chatClient;
    private final AuthUtil authUtil;
    private final ProjectFileService projectFileService;
    private final FileTreeContextAdvisor fileTreeContextAdvisor;
    private final LlmResponseParser llmResponseParser;
    private final ChatSessionRepository chatSessionRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ChatEventRepository chatEventRepository;
    private final UsageLogRepository usageLogRepository;
    private final UsageService usageService;

    private static final Pattern FILE_TAG_PATTERN = Pattern.compile("<file\\s+path=\"([^\"]+)\"\\s*>(.*?)</file>", Pattern.DOTALL);

    @Override
    @PreAuthorize("@security.canEditProject(#projectId)")
    public Flux<StreamResponse> streamResponse(String userMessage, Long projectId) {

        usageService.checkDailyTokensUsage();

        Long userId = authUtil.getCurrentUserId();

        ChatSession chatSession = createChatSessionIfNotExists(projectId, userId);

        Map<String, Object> advisorParams = Map.of(
                "userId", userId,
                "projectId", projectId
        );

        StringBuilder fullResponseBuffer = new StringBuilder();

        CodeGenerationTools codeGenerationTools = new CodeGenerationTools(projectFileService, projectId);

        AtomicReference<Long> startTime = new AtomicReference<>(System.currentTimeMillis());
        AtomicReference<Long> endTime = new AtomicReference<>(0L);
        AtomicReference<Usage> usageRef = new AtomicReference<>();

        return chatClient.prompt()
                .system(PromptUtils.CODE_GENERATION_SYSTEM_PROMPT)
                .user(userMessage)
                .tools(codeGenerationTools)
                .advisors(advisorSpec -> {
                            advisorSpec.params(advisorParams);
                            advisorSpec.advisors(fileTreeContextAdvisor);
                        }
                )
                .stream()
                .chatResponse()
                .doOnNext(response -> {
                    String content = response.getResult().getOutput().getText();

                    if(content != null && !content.isEmpty() && endTime.get() == 0) { // first non-empty chunk received
                        endTime.set(System.currentTimeMillis());
                    }

                    if(response.getMetadata().getUsage() != null) {
                        usageRef.set(response.getMetadata().getUsage());
                    }

                    fullResponseBuffer.append(content);
                })
                .doOnComplete(() ->
                        Schedulers.boundedElastic().schedule(() -> {
                            try {
                                long duration = (endTime.get() - startTime.get()) /  1000;
//                                parseAndSaveFiles(fullResponseBuffer.toString(), projectId);
                                finalizeChats(userMessage, chatSession, fullResponseBuffer.toString(), duration, usageRef.get());
                            } catch (Exception exception) {
                                log.error("Failed to save generated files for projectId: {}", projectId, exception);
                            }
                        })
                )
                .doOnError(error -> log.error("Error during AI streaming for projectId: {}", projectId, error))
                .map(response -> {
                    String text = response.getResult().getOutput().getText();
                    return new StreamResponse(text != null ? text : "");
                });
    };

    private void finalizeChats(String userMessage, ChatSession chatSession, String fullText, Long duration, Usage usage) {
        Long projectId = chatSession.getProject().getId();

        if(usage != null) {
            int totalTokens = usage.getTotalTokens();
            usageService.recordTokenUsage(chatSession.getUser().getId(), totalTokens);
        }

        // Save the User message
        chatMessageRepository.save(
                ChatMessage.builder()
                        .chatSession(chatSession)
                        .role(MessageRole.USER)
                        .content(userMessage)
                        .tokensUsed(usage.getPromptTokens())
                        .build()
        );

        ChatMessage assistantChatMessage = ChatMessage.builder()
                .role(MessageRole.ASSISTANT)
                .content("Assistant Message here...")
                .chatSession(chatSession)
                .tokensUsed(usage.getCompletionTokens())
                .build();

        assistantChatMessage = chatMessageRepository.save(assistantChatMessage);

        List<ChatEvent> chatEventList = llmResponseParser.parseChatEvents(fullText, assistantChatMessage);
        chatEventList.addFirst(ChatEvent.builder()
                .type(ChatEventType.THOUGHT)
                .chatMessage(assistantChatMessage)
                .content("Thought for "+duration+"s")
                .sequenceOrder(0)
                .build());

        chatEventList.stream()
                .filter(e -> e.getType() == ChatEventType.FILE_EDIT)
                .forEach(e -> projectFileService.saveFile(projectId, e.getFilePath(), e.getContent()));

        chatEventRepository.saveAll(chatEventList);
    }

//    private void parseAndSaveFiles(String fullResponse, Long projectId) {
//        String dummy = """
//                <message> I'm going to read the files and genereate the code </message>
//                <file path="src/App.jsx">
//                    import App from './App.jsx';
//                    .....
//                </file>
//                <message> I'm going to read the files and genereate the code </message>
//                <file path="src/App.jsx">
//                    import App from './App.jsx';
//                    .....
//                </file>
//                """;
//        if (fullResponse == null || fullResponse.isBlank()) {
//            log.warn("LLM returned an empty response for projectId: {}", projectId);
//            return;
//        }
//
//        Matcher matcher = FILE_TAG_PATTERN.matcher(fullResponse);
//        int savedFileCount = 0;
//        while (matcher.find()) {
//            String filePath = matcher.group(1).trim();
//            String fileContent = matcher.group(2).trim();
//
//            if (filePath.isBlank() || fileContent.isBlank()) {
//                log.warn("Skipping empty file block for projectId: {}", projectId);
//                continue;
//            }
//
//            projectFileService.saveFile(projectId, filePath, fileContent);
//            savedFileCount++;
//        }
//        if (savedFileCount == 0) {
//            log.warn("No file tags found in LLM response for projectId: {}", projectId);
//            return;
//        }
//        log.info("Successfully saved {} files for projectId: {}", savedFileCount, projectId);
//    }

    private ChatSession createChatSessionIfNotExists(Long projectId, Long userId) {
        ChatSessionId chatSessionId = new ChatSessionId(projectId, userId);
        ChatSession chatSession = chatSessionRepository.findById(chatSessionId).orElse(null);

        if(chatSession == null) {
            Project project = projectRepository.findById(projectId)
                    .orElseThrow(() -> new ResourceNotFoundException("Project", projectId.toString()));
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User", userId.toString()));

            chatSession = ChatSession.builder()
                    .id(chatSessionId)
                    .project(project)
                    .user(user)
                    .build();

            chatSession = chatSessionRepository.save(chatSession);
        }
        return chatSession;
    }
}
