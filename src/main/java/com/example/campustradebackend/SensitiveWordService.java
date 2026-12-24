package com.example.campustradebackend;

import jakarta.annotation.PostConstruct;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 敏感词过滤服务：从 classpath:sensitive-words.txt 加载词库，
 * 对发布商品、留言等用户生成内容进行统一检测。
 */
@Service
public class SensitiveWordService {

    // 兜底基础词库（词库文件读取失败时仍能工作）
    private static final List<String> BUILTIN_WORDS = Arrays.asList(
            "傻逼", "煞笔", "沙比", "尼玛", "草泥马", "去死", "白痴", "弱智", "脑残",
            "刷单", "兼职刷单", "代刷", "返利", "博彩", "赌博", "私彩",
            "毒品", "大麻", "海洛因", "冰毒", "枪支", "弹药", "管制刀具",
            "色情", "黄色网站", "约炮", "包养", "成人片",
            "加微信", "微信号", "扫码加", "微商"
    );

    // 词库（线程安全，支持运行期动态新增）
    private final Set<String> words = ConcurrentHashMap.newKeySet();

    @PostConstruct
    public void init() {
        for (String w : BUILTIN_WORDS) addWord(w);
        try {
            ClassPathResource resource = new ClassPathResource("sensitive-words.txt");
            if (resource.exists()) {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        String w = line.trim();
                        if (w.isEmpty() || w.startsWith("#")) continue;
                        addWord(w);
                    }
                }
            }
        } catch (Exception e) {
            // 词库文件读取失败时静默降级，仍使用内置词库
            System.err.println("[SensitiveWord] 读取词库文件失败，使用内置词库: " + e.getMessage());
        }
    }

    private void addWord(String w) {
        if (w != null && !w.trim().isEmpty()) {
            words.add(normalize(w));
        }
    }

    private String normalize(String s) {
        return s.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * 检测多个文本，返回命中的敏感词（去重）。未命中返回空集合。
     */
    public Set<String> check(String... texts) {
        Set<String> hits = new LinkedHashSet<>();
        if (texts == null) return hits;
        for (String text : texts) {
            if (text == null || text.isEmpty()) continue;
            String lower = normalize(text);
            for (String w : words) {
                if (!w.isEmpty() && lower.contains(w)) {
                    hits.add(w);
                }
            }
        }
        return hits;
    }

    /**
     * 是否包含敏感词
     */
    public boolean contains(String text) {
        return !check(text).isEmpty();
    }

    /**
     * 返回第一个命中的敏感词，便于提示；未命中返回 null
     */
    public String firstHit(String... texts) {
        Set<String> hits = check(texts);
        return hits.isEmpty() ? null : hits.iterator().next();
    }

    /**
     * 对文本中的敏感词做脱敏，替换为 ***。
     */
    public String mask(String text) {
        if (text == null) return null;
        String result = text;
        for (String w : words) {
            if (!w.isEmpty()) {
                String regex = "(?i)" + java.util.regex.Pattern.quote(w);
                result = result.replaceAll(regex, "***");
            }
        }
        return result;
    }

    /**
     * 词库大小
     */
    public int size() {
        return words.size();
    }

    /**
     * 词库快照（用于管理端查看/维护）
     */
    public List<String> listWords() {
        List<String> list = new ArrayList<>(words);
        Collections.sort(list);
        return list;
    }

    /**
     * 运行期新增敏感词
     */
    public boolean add(String word) {
        if (word == null || word.trim().isEmpty()) return false;
        return words.add(normalize(word));
    }
}
