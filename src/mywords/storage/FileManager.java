/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package mywords.storage;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import mywords.exception.InvalidInputException;
import mywords.exception.StorageFullException;
import mywords.model.Codes;
import mywords.model.Communicator;
import mywords.model.CommunicationProfile;
import mywords.model.ConversationPartner;
import mywords.model.Feedback;
import mywords.model.Phrase;
import mywords.model.Supporter;
import mywords.model.User;
public class FileManager
{
    // Owner: Role A. 所有资料的数组 + counter + .txt 存读 (INTEGRATION.md §3 + §5)
    // 规则: 只用 array + int counter,不用 ArrayList/HashMap;占用的格子是 [0, count)
    // public 方法都是 synchronized: 画面 thread 在存档时,背景 thread (AI 请求) 不会同时读到改了一半的数组
    // Step 1: 数组的 find / get / save / delete. Step 2: RecordCodec. Step 3: 读写 .txt
    public static final int MAX_USERS = 100; //容量是提议值,全组同意后再定
    public static final int MAX_BROWSER_RECORDS = 2500;
    public static final int MAX_PROFILES = 20;
    public static final int MAX_PARTNERS = 200;
    public static final int MAX_PHRASES = 1000;
    public static final int MAX_FEEDBACK = 2000;
    public static final long MAX_LOG_BYTES = 5L * 1024 * 1024; //ai_log.txt 上限 5 MB
    private static final String USERS_FILE = "users.txt"; //档名集中在这里,改一个地方就好
    private static final String PROFILES_FILE = "profiles.txt";
    private static final String PARTNERS_FILE = "partners.txt";
    private static final String PHRASES_FILE = "phrases.txt";
    private static final String FEEDBACK_FILE = "feedback.txt";
    private static final String AI_LOG_FILE = "ai_log.txt";
    private final String dataFolder; //例如 "data",放 users.txt / profiles.txt ... (已被 .gitignore 忽略)
    private User[] users = new User[MAX_USERS];
    private int userCount = 0; //现在用了几格
    private CommunicationProfile[] profiles = new CommunicationProfile[MAX_PROFILES];
    private int profileCount = 0;
    private ConversationPartner[] partners = new ConversationPartner[MAX_PARTNERS];
    private int partnerCount = 0;
    private Phrase[] phrases = new Phrase[MAX_PHRASES];
    private int phraseCount = 0;
    private Feedback[] feedbacks = new Feedback[MAX_FEEDBACK];
    private int feedbackCount = 0;
    // 备份: 每次要改资料前先复制一份,写档失败就换回来 (rollback)
    private User[] backupUsers;
    private CommunicationProfile[] backupProfiles;
    private ConversationPartner[] backupPartners;
    private Phrase[] backupPhrases;
    private Feedback[] backupFeedbacks;
    private int[] backupCounts;
    public FileManager(String dataFolder)
    {
        this.dataFolder = dataFolder;
    }
    public synchronized String getDataFolder()
    {
        return dataFolder;
    }
    // ===================== Step 3: 读档 =====================
    private String[] readDataLines(String fileName, String type, int maxRecords) throws IOException, InvalidInputException, StorageFullException
    {
        File file = new File(dataFolder, fileName); //data/users.txt 这样
        if (!file.exists()) //第一次运行还没有档案 -> 当作 0 笔
        {
            return new String[0];
        }
        String[] buffer = new String[maxRecords]; //先开最大容量
        int count = 0;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) //try-with-resources: 用完自动关档
        {
            String header = reader.readLine(); //第一行是标头
            if (header != null && header.startsWith("﻿")) //用 Notepad 存过可能多了 BOM 隐形字,去掉
            {
                header = header.substring(1);
            }
            String expected = "#MyWords|1|" + type;
            if (header == null || !header.equals(expected)) //标头不对 = 不是我们的档案或版本不对
            {
                throw new InvalidInputException(fileName + ": first line must be " + expected);
            }
            String line = reader.readLine();
            while (line != null) //一直读到档案结尾 (readLine 回传 null)
            {
                if (!line.isEmpty()) //空行跳过
                {
                    if (count >= maxRecords) //资料比容量还多
                    {
                        throw new StorageFullException(fileName + " has more than " + maxRecords + " records.");
                    }
                    buffer[count] = line;
                    count++;
                }
                line = reader.readLine();
            }
        }
        String[] result = new String[count]; //缩成刚好大小
        for (int i = 0; i < count; i++)
        {
            result[i] = buffer[i];
        }
        return result;
    }
    public synchronized void loadAll() throws IOException, InvalidInputException, StorageFullException
    {
        // 重点: 先全部读进 "临时数组" 检查完,全部 OK 才换掉真正的数组 -> 档案坏了也不会只读一半
        String[] lines = readDataLines(USERS_FILE, "USERS", MAX_USERS);
        User[] newUsers = new User[MAX_USERS];
        for (int i = 0; i < lines.length; i++)
        {
            String[] f = parseLine(lines[i], 5, USERS_FILE, i); //userId|type|displayName|profileId|supporterAuthorized
            if (f[1].equals("COMMUNICATOR")) //依 type 建不同的子类 -> 都放进 User[] (polymorphism)
            {
                newUsers[i] = new Communicator(f[0], f[2], f[3]);
            }
            else if (f[1].equals("SUPPORTER"))
            {
                newUsers[i] = new Supporter(f[0], f[2], f[3], parseBool(f[4], USERS_FILE, i));
            }
            else
            {
                throw new InvalidInputException(USERS_FILE + " line " + (i + 2) + ": unknown user type " + f[1]);
            }
        }
        int newUserCount = lines.length;
        lines = readDataLines(PROFILES_FILE, "PROFILES", MAX_PROFILES);
        CommunicationProfile[] newProfiles = new CommunicationProfile[MAX_PROFILES];
        for (int i = 0; i < lines.length; i++)
        {
            String[] f = parseLine(lines[i], 6, PROFILES_FILE, i); //profileId|ownerUserId|displayName|languageStyle|preferredTone|aiSharingEnabled
            newProfiles[i] = new CommunicationProfile(f[0], f[1], f[2], f[3], f[4], parseBool(f[5], PROFILES_FILE, i));
        }
        int newProfileCount = lines.length;
        lines = readDataLines(PARTNERS_FILE, "PARTNERS", MAX_PARTNERS);
        ConversationPartner[] newPartners = new ConversationPartner[MAX_PARTNERS];
        for (int i = 0; i < lines.length; i++)
        {
            String[] f = parseLine(lines[i], 5, PARTNERS_FILE, i); //partnerId|profileId|contextCode|label|preferredTone
            newPartners[i] = new ConversationPartner(f[0], f[1], f[2], f[3], f[4]);
        }
        int newPartnerCount = lines.length;
        lines = readDataLines(PHRASES_FILE, "PHRASES", MAX_PHRASES);
        Phrase[] newPhrases = new Phrase[MAX_PHRASES];
        for (int i = 0; i < lines.length; i++)
        {
            String[] f = parseLine(lines[i], 8, PHRASES_FILE, i); //phraseId|profileId|partnerId|contextCode|keywords|confirmedText|allowAIReuse|createdAt
            newPhrases[i] = new Phrase(f[0], f[1], f[2], f[3], f[4], f[5], parseBool(f[6], PHRASES_FILE, i), parseTime(f[7], PHRASES_FILE, i));
        }
        int newPhraseCount = lines.length;
        lines = readDataLines(FEEDBACK_FILE, "FEEDBACK", MAX_FEEDBACK);
        Feedback[] newFeedbacks = new Feedback[MAX_FEEDBACK];
        for (int i = 0; i < lines.length; i++)
        {
            String[] f = parseLine(lines[i], 11, FEEDBACK_FILE, i); //feedbackId|profileId|partnerId|contextCode|keywords|candidateText|decisionCode|reasonCode|confirmedText|allowAIReuse|createdAt
            newFeedbacks[i] = new Feedback(f[0], f[1], f[2], f[3], f[4], f[5], f[6], f[7], f[8], parseBool(f[9], FEEDBACK_FILE, i), parseTime(f[10], FEEDBACK_FILE, i));
        }
        int newFeedbackCount = lines.length;
        // 全部读完了 -> 先暂时换上新资料,再用 Step 1 写好的检查逐笔验证
        User[] oldUsers = users; //备份旧的,验证失败要换回来
        CommunicationProfile[] oldProfiles = profiles;
        ConversationPartner[] oldPartners = partners;
        Phrase[] oldPhrases = phrases;
        Feedback[] oldFeedbacks = feedbacks;
        int[] oldCounts = {userCount, profileCount, partnerCount, phraseCount, feedbackCount};
        users = newUsers;
        userCount = newUserCount;
        profiles = newProfiles;
        profileCount = newProfileCount;
        partners = newPartners;
        partnerCount = newPartnerCount;
        phrases = newPhrases;
        phraseCount = newPhraseCount;
        feedbacks = newFeedbacks;
        feedbackCount = newFeedbackCount;
        try
        {
            validateLoadedData(); //有问题会 throw InvalidInputException
        }
        catch (InvalidInputException e) //验证失败 -> 全部换回旧资料,再把错误丢出去
        {
            users = oldUsers;
            profiles = oldProfiles;
            partners = oldPartners;
            phrases = oldPhrases;
            feedbacks = oldFeedbacks;
            userCount = oldCounts[0];
            profileCount = oldCounts[1];
            partnerCount = oldCounts[2];
            phraseCount = oldCounts[3];
            feedbackCount = oldCounts[4];
            throw e;
        }
    }
    private static String[] parseLine(String line, int fieldCount, String fileName, int index) throws InvalidInputException
    {
        try
        {
            return RecordCodec.split(line, fieldCount);
        }
        catch (InvalidInputException e) //加上档名和第几行,方便找错 (+2 = 标头那一行 + 从 1 开始算)
        {
            throw new InvalidInputException(fileName + " line " + (index + 2) + ": " + e.getMessage());
        }
    }
    private static boolean parseBool(String text, String fileName, int index) throws InvalidInputException
    {
        try
        {
            return RecordCodec.parseBoolean(text);
        }
        catch (InvalidInputException e)
        {
            throw new InvalidInputException(fileName + " line " + (index + 2) + ": " + e.getMessage());
        }
    }
    private static long parseTime(String text, String fileName, int index) throws InvalidInputException
    {
        try
        {
            return RecordCodec.parseLong(text);
        }
        catch (InvalidInputException e)
        {
            throw new InvalidInputException(fileName + " line " + (index + 2) + ": " + e.getMessage());
        }
    }
    private void validateLoadedData() throws InvalidInputException
    {
        for (int i = 0; i < userCount; i++)
        {
            requireText(users[i].getUserId(), "User ID");
            if (findUserIndex(users[i].getUserId()) != i) //find 找到的是更前面那格 = ID 重复
            {
                throw new InvalidInputException(USERS_FILE + ": duplicate ID " + users[i].getUserId());
            }
        }
        for (int i = 0; i < profileCount; i++)
        {
            requireText(profiles[i].getProfileId(), "Profile ID");
            if (findProfileIndex(profiles[i].getProfileId()) != i)
            {
                throw new InvalidInputException(PROFILES_FILE + ": duplicate ID " + profiles[i].getProfileId());
            }
        }
        for (int i = 0; i < partnerCount; i++)
        {
            if (findPartnerIndex(partners[i].getPartnerId()) != i)
            {
                throw new InvalidInputException(PARTNERS_FILE + ": duplicate ID " + partners[i].getPartnerId());
            }
            getProfile(partners[i].getProfileId()); //partner 指向的 profile 一定要存在
            if (!Codes.isValid(partners[i].getContextCode(), Codes.CONTEXTS))
            {
                throw new InvalidInputException(PARTNERS_FILE + ": unknown context " + partners[i].getContextCode());
            }
        }
        for (int i = 0; i < phraseCount; i++)
        {
            if (findPhraseIndex(phrases[i].getPhraseId()) != i)
            {
                throw new InvalidInputException(PHRASES_FILE + ": duplicate ID " + phrases[i].getPhraseId());
            }
            validatePhrase(phrases[i]); //重用 Step 1 的检查 (profile/partner 配对、场景一致)
        }
        for (int i = 0; i < feedbackCount; i++)
        {
            if (findFeedbackIndex(feedbacks[i].getFeedbackId()) != i)
            {
                throw new InvalidInputException(FEEDBACK_FILE + ": duplicate ID " + feedbacks[i].getFeedbackId());
            }
            validateFeedback(feedbacks[i]);
        }
    }
    // ===================== Step 3: 写档 =====================
    private void writeDataFile(String fileName, String type, String[] lines) throws IOException
    {
        Path folder = Files.createDirectories(Path.of(dataFolder));
        Path target = folder.resolve(fileName);
        checkWritableTarget(target);
        Path temp = Files.createTempFile(folder, "mywords-stage-", ".tmp");
        try {
            writeText(temp, type, lines);
            replaceFile(temp, target);
        } finally {
            deleteTemporary(temp);
        }
    }

    private static void checkWritableTarget(Path path) throws IOException
    {
        if (Files.exists(path, LinkOption.NOFOLLOW_LINKS) && !Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Expected a regular data file: " + path.getFileName());
    }

    private static void writeText(Path path, String type, String[] lines) throws IOException
    {
        try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8))
        {
            writer.write("#MyWords|1|" + type);
            writer.newLine();
            for (String line : lines)
            {
                writer.write(line);
                writer.newLine();
            }
        }
    }

    private static void replaceFile(Path source, Path target) throws IOException
    {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void deleteTemporary(Path path)
    {
        if (path == null) return;
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            // A cleanup failure must not turn a successful replacement into a failed save.
            System.err.println("MyWords could not remove a temporary data file.");
        }
    }

    /** Stage and back up all participating files before replacing the first one. */
    private void writeFiles(String[][] data) throws IOException
    {
        String[] names = {USERS_FILE, PROFILES_FILE, PARTNERS_FILE, PHRASES_FILE, FEEDBACK_FILE, "browser.txt"};
        String[] types = {"USERS", "PROFILES", "PARTNERS", "PHRASES", "FEEDBACK", "BROWSER"};
        Path folder = Files.createDirectories(Path.of(dataFolder));
        Path[] targets = new Path[data.length];
        Path[] pending = new Path[data.length];
        Path[] previous = new Path[data.length];
        int published = 0;
        boolean keepBackups = false;
        try {
            for (int i = 0; i < data.length; i++) {
                targets[i] = folder.resolve(names[i]);
                checkWritableTarget(targets[i]);
                pending[i] = Files.createTempFile(folder, names[i] + "-", ".stage");
                writeText(pending[i], types[i], data[i]);
                if (Files.exists(targets[i])) {
                    previous[i] = Files.createTempFile(folder, names[i] + "-", ".backup");
                    Files.copy(targets[i], previous[i], StandardCopyOption.REPLACE_EXISTING);
                }
            }
            while (published < data.length) {
                replaceFile(pending[published], targets[published]);
                published++;
            }
        } catch (IOException failure) {
            for (int i = published - 1; i >= 0; i--) {
                try {
                    if (previous[i] == null) Files.deleteIfExists(targets[i]);
                    else replaceFile(previous[i], targets[i]);
                } catch (IOException rollback) {
                    failure.addSuppressed(rollback);
                    keepBackups = true;
                }
            }
            throw failure;
        } finally {
            for (Path path : pending) deleteTemporary(path);
            if (!keepBackups) for (Path path : previous) deleteTemporary(path);
        }
    }

    public synchronized void saveAll() throws IOException
    {
        saveAll(null);
    }

    private void saveAll(String[][] browserRecords) throws IOException
    {
        String[][] data = new String[browserRecords == null ? 5 : 6][];
        String[] lines = new String[userCount];
        for (int i = 0; i < userCount; i++)
        {
            boolean authorized = false;
            if (users[i] instanceof Supporter) //只有 Supporter 才有授权 flag
            {
                authorized = ((Supporter) users[i]).isSupporterAuthorized(); //cast 成 Supporter 才能叫它自己的方法
            }
            lines[i] = RecordCodec.join(new String[] {users[i].getUserId(), users[i].getTypeCode(), users[i].getDisplayName(), users[i].getProfileId(), String.valueOf(authorized)});
        }
        data[0] = lines;
        lines = new String[profileCount];
        for (int i = 0; i < profileCount; i++)
        {
            CommunicationProfile p = profiles[i];
            lines[i] = RecordCodec.join(new String[] {p.getProfileId(), p.getOwnerUserId(), p.getDisplayName(), p.getLanguageStyle(), p.getPreferredTone(), String.valueOf(p.isAiSharingEnabled())});
        }
        data[1] = lines;
        lines = new String[partnerCount];
        for (int i = 0; i < partnerCount; i++)
        {
            ConversationPartner c = partners[i];
            lines[i] = RecordCodec.join(new String[] {c.getPartnerId(), c.getProfileId(), c.getContextCode(), c.getLabel(), c.getPreferredTone()});
        }
        data[2] = lines;
        lines = new String[phraseCount];
        for (int i = 0; i < phraseCount; i++)
        {
            Phrase p = phrases[i];
            lines[i] = RecordCodec.join(new String[] {p.getPhraseId(), p.getProfileId(), p.getPartnerId(), p.getContextCode(), p.getKeywords(), p.getConfirmedText(), String.valueOf(p.isAllowAIReuse()), String.valueOf(p.getCreatedAt())});
        }
        data[3] = lines;
        lines = new String[feedbackCount];
        for (int i = 0; i < feedbackCount; i++)
        {
            Feedback f = feedbacks[i];
            lines[i] = RecordCodec.join(new String[] {f.getFeedbackId(), f.getProfileId(), f.getPartnerId(), f.getContextCode(), f.getKeywords(), f.getCandidateText(), f.getDecisionCode(), f.getReasonCode(), f.getConfirmedText(), String.valueOf(f.isAllowAIReuse()), String.valueOf(f.getCreatedAt())});
        }
        data[4] = lines;
        if (browserRecords != null) data[5] = encodeBrowserRecords(browserRecords);
        writeFiles(data);
    }
    // ===================== Rollback: 写档失败 -> 内存资料换回改之前的样子 =====================
    private void backup()
    {
        backupUsers = users.clone(); //数组的 clone() = 复制一个新数组 (格子里还是同样的物件)
        backupProfiles = profiles.clone();
        backupPartners = partners.clone();
        backupPhrases = phrases.clone();
        backupFeedbacks = feedbacks.clone();
        backupCounts = new int[] {userCount, profileCount, partnerCount, phraseCount, feedbackCount}; //counter 也要记
    }
    private void restore()
    {
        users = backupUsers; //把备份的数组换回去
        profiles = backupProfiles;
        partners = backupPartners;
        phrases = backupPhrases;
        feedbacks = backupFeedbacks;
        userCount = backupCounts[0];
        profileCount = backupCounts[1];
        partnerCount = backupCounts[2];
        phraseCount = backupCounts[3];
        feedbackCount = backupCounts[4];
    }
    private void commit() throws IOException
    {
        commit(null);
    }

    private void commit(String[][] browserRecords) throws IOException
    {
        try
        {
            saveAll(browserRecords); //写进 .txt
        }
        catch (IOException e) //写档失败
        {
            restore(); //内存换回改之前的样子,画面就不会显示"假的"已保存资料
            throw new IOException("Could not save to " + dataFolder + ". Check storage before retrying.", e);
        }
    }
    // ===================== 小工具 =====================
    private static void requireText(String value, String fieldName) throws InvalidInputException
    {
        if (value == null || value.trim().isEmpty()) //null 或者只有空格 = 没填
        {
            throw new InvalidInputException(fieldName + " cannot be empty.");
        }
    }
    // ===================== find: 用 loop 找位置 (index),找不到回传 -1 =====================
    private int findUserIndex(String userId)
    {
        for (int i = 0; i < userCount; i++) //只看用过的格子 [0, userCount),后面都是 null
        {
            if (users[i].getUserId().equals(userId)) //String 要用 equals 比,不能用 ==
            {
                return i; //找到就马上回传位置
            }
        }
        return -1; //整个 loop 跑完都没有 = 找不到
    }
    private int findProfileIndex(String profileId)
    {
        for (int i = 0; i < profileCount; i++)
        {
            if (profiles[i].getProfileId().equals(profileId))
            {
                return i;
            }
        }
        return -1;
    }
    private int findPartnerIndex(String partnerId)
    {
        for (int i = 0; i < partnerCount; i++)
        {
            if (partners[i].getPartnerId().equals(partnerId))
            {
                return i;
            }
        }
        return -1;
    }
    private int findPhraseIndex(String phraseId)
    {
        for (int i = 0; i < phraseCount; i++)
        {
            if (phrases[i].getPhraseId().equals(phraseId))
            {
                return i;
            }
        }
        return -1;
    }
    private int findFeedbackIndex(String feedbackId)
    {
        for (int i = 0; i < feedbackCount; i++)
        {
            if (feedbacks[i].getFeedbackId().equals(feedbackId))
            {
                return i;
            }
        }
        return -1;
    }
    // ===================== get: 回传资料 (副本,不是内部数组本身) =====================
    public synchronized User[] getUsers()
    {
        User[] copy = new User[userCount]; //刚好 userCount 格,不多不少,外面直接用 .length
        for (int i = 0; i < userCount; i++)
        {
            copy[i] = users[i]; //一格一格抄过去
        }
        return copy; //外面改这个副本,不会弄坏我们的数组
    }
    public synchronized CommunicationProfile[] getProfiles()
    {
        CommunicationProfile[] copy = new CommunicationProfile[profileCount];
        for (int i = 0; i < profileCount; i++)
        {
            copy[i] = profiles[i];
        }
        return copy;
    }
    public synchronized CommunicationProfile getProfile(String profileId) throws InvalidInputException
    {
        int index = findProfileIndex(profileId); //先找位置
        if (index == -1) //找不到就 throw,不回传 null
        {
            throw new InvalidInputException("Profile not found: " + profileId);
        }
        return profiles[index];
    }
    public synchronized ConversationPartner getPartner(String profileId, String partnerId) throws InvalidInputException
    {
        int index = findPartnerIndex(partnerId);
        if (index == -1 || !partners[index].getProfileId().equals(profileId)) //找不到,或者是别人 profile 的 partner,都不给
        {
            throw new InvalidInputException("Conversation partner not found for this profile: " + partnerId);
        }
        return partners[index];
    }
    public synchronized ConversationPartner[] getPartners(String profileId) throws InvalidInputException
    {
        getProfile(profileId); //先确定 profile 存在 (不存在会 throw)
        int matches = 0;
        for (int i = 0; i < partnerCount; i++) //第 1 圈: 先数有几个符合
        {
            if (partners[i].getProfileId().equals(profileId))
            {
                matches++;
            }
        }
        ConversationPartner[] result = new ConversationPartner[matches]; //知道数量了才开刚好大小的数组
        int k = 0; //result 下一格要放的位置
        for (int i = 0; i < partnerCount; i++) //第 2 圈: 把符合的放进去
        {
            if (partners[i].getProfileId().equals(profileId))
            {
                result[k] = partners[i];
                k++;
            }
        }
        return result; //没有符合的话就是长度 0 的数组,不是 null
    }
    public synchronized Phrase[] getPhrases(String profileId, String partnerId) throws InvalidInputException
    {
        getPartner(profileId, partnerId); //检查 profile + partner 存在而且配对
        int matches = 0;
        for (int i = 0; i < phraseCount; i++) //第 1 圈: 数
        {
            if (phrases[i].getProfileId().equals(profileId) && phrases[i].getPartnerId().equals(partnerId))
            {
                matches++;
            }
        }
        Phrase[] result = new Phrase[matches];
        int k = 0;
        for (int i = 0; i < phraseCount; i++) //第 2 圈: 放
        {
            if (phrases[i].getProfileId().equals(profileId) && phrases[i].getPartnerId().equals(partnerId))
            {
                result[k] = phrases[i];
                k++;
            }
        }
        return result;
    }
    public synchronized Feedback[] getFeedback(String profileId, String partnerId) throws InvalidInputException
    {
        getPartner(profileId, partnerId);
        int matches = 0;
        for (int i = 0; i < feedbackCount; i++)
        {
            if (feedbacks[i].getProfileId().equals(profileId) && feedbacks[i].getPartnerId().equals(partnerId))
            {
                matches++;
            }
        }
        Feedback[] result = new Feedback[matches];
        int k = 0;
        for (int i = 0; i < feedbackCount; i++)
        {
            if (feedbacks[i].getProfileId().equals(profileId) && feedbacks[i].getPartnerId().equals(partnerId))
            {
                result[k] = feedbacks[i];
                k++;
            }
        }
        return result;
    }
    // ===================== save: upsert (同 ID = 更新,新 ID = 加在最后) =====================
    public synchronized void saveUser(User user) throws InvalidInputException, StorageFullException, IOException
    {
        backup(); //先备份,写档失败可以还原
        if (user == null)
        {
            throw new InvalidInputException("User is missing.");
        }
        requireText(user.getUserId(), "User ID");
        requireText(user.getDisplayName(), "Display name");
        int index = findUserIndex(user.getUserId());
        if (index != -1) //已经有这个 ID -> 盖过去 (更新)
        {
            users[index] = user;
        }
        else //新的 -> 放在第一个空格 users[userCount]
        {
            if (userCount >= MAX_USERS) //满了: throw,不能偷偷丢掉
            {
                throw new StorageFullException("User storage is full (" + MAX_USERS + ").");
            }
            users[userCount] = user;
            userCount++; //用了一格,counter +1
        }
        commit(); //写进 .txt;失败会自动还原
    }
    public synchronized void saveProfile(CommunicationProfile profile) throws InvalidInputException, StorageFullException, IOException
    {
        backup(); //先备份,写档失败可以还原
        if (profile == null)
        {
            throw new InvalidInputException("Profile is missing.");
        }
        requireText(profile.getProfileId(), "Profile ID");
        requireText(profile.getOwnerUserId(), "Profile owner");
        requireText(profile.getDisplayName(), "Profile name");
        int index = findProfileIndex(profile.getProfileId());
        if (index != -1)
        {
            profiles[index] = profile;
        }
        else
        {
            if (profileCount >= MAX_PROFILES)
            {
                throw new StorageFullException("Profile storage is full (" + MAX_PROFILES + ").");
            }
            profiles[profileCount] = profile;
            profileCount++;
        }
        commit();
    }
    public synchronized void savePartner(ConversationPartner partner) throws InvalidInputException, StorageFullException, IOException
    {
        backup(); //先备份,写档失败可以还原
        if (partner == null)
        {
            throw new InvalidInputException("Conversation partner is missing.");
        }
        requireText(partner.getPartnerId(), "Partner ID");
        requireText(partner.getLabel(), "Partner name");
        getProfile(partner.getProfileId()); //profile 一定要先存在
        if (!Codes.isValid(partner.getContextCode(), Codes.CONTEXTS)) //只能是 FAMILY / FRIENDS / HEALTHCARE
        {
            throw new InvalidInputException("Unknown context: " + partner.getContextCode());
        }
        int index = findPartnerIndex(partner.getPartnerId());
        if (index != -1)
        {
            if (!partners[index].getProfileId().equals(partner.getProfileId())) //不能把 partner 搬去别人的 profile
            {
                throw new InvalidInputException("Partner " + partner.getPartnerId() + " belongs to another profile.");
            }
            partners[index] = partner;
        }
        else
        {
            if (partnerCount >= MAX_PARTNERS)
            {
                throw new StorageFullException("Partner storage is full (" + MAX_PARTNERS + ").");
            }
            partners[partnerCount] = partner;
            partnerCount++;
        }
        commit();
    }
    private void validatePhrase(Phrase phrase) throws InvalidInputException
    {
        if (phrase == null)
        {
            throw new InvalidInputException("Phrase is missing.");
        }
        requireText(phrase.getPhraseId(), "Phrase ID");
        requireText(phrase.getConfirmedText(), "Confirmed sentence");
        ConversationPartner partner = getPartner(phrase.getProfileId(), phrase.getPartnerId()); //profile + partner 要配对
        if (!partner.getContextCode().equals(phrase.getContextCode())) //phrase 的场景要跟 partner 一样
        {
            throw new InvalidInputException("Phrase context does not match the conversation partner.");
        }
    }
    private void putPhrase(Phrase phrase)
    {
        int index = findPhraseIndex(phrase.getPhraseId());
        if (index != -1)
        {
            phrases[index] = phrase; //更新
        }
        else
        {
            phrases[phraseCount] = phrase; //新增 (调用前已经检查过容量)
            phraseCount++;
        }
    }
    public synchronized void savePhrase(Phrase phrase) throws InvalidInputException, StorageFullException, IOException
    {
        backup(); //先备份,写档失败可以还原
        validatePhrase(phrase); //1. 先检查,不合法就 throw,数组完全没被改
        if (findPhraseIndex(phrase.getPhraseId()) == -1 && phraseCount >= MAX_PHRASES) //2. 新的而且满了
        {
            throw new StorageFullException("Phrase storage is full (" + MAX_PHRASES + ").");
        }
        putPhrase(phrase); //3. 检查都过了才真的改数组
        commit();
    }
    private void validateFeedback(Feedback feedback) throws InvalidInputException
    {
        if (feedback == null)
        {
            throw new InvalidInputException("Feedback is missing.");
        }
        requireText(feedback.getFeedbackId(), "Feedback ID");
        if (!Codes.isValid(feedback.getDecisionCode(), Codes.DECISIONS))
        {
            throw new InvalidInputException("Unknown decision: " + feedback.getDecisionCode());
        }
        if (!Codes.isValid(feedback.getReasonCode(), Codes.REASONS))
        {
            throw new InvalidInputException("Unknown reason: " + feedback.getReasonCode());
        }
        if (feedback.getDecisionCode().equals("EDIT")) //EDIT 一定要有用户改好的句子
        {
            requireText(feedback.getConfirmedText(), "Edited sentence");
        }
        ConversationPartner partner = getPartner(feedback.getProfileId(), feedback.getPartnerId());
        if (!partner.getContextCode().equals(feedback.getContextCode()))
        {
            throw new InvalidInputException("Feedback context does not match the conversation partner.");
        }
    }
    public synchronized void recordDecision(Feedback feedback, Phrase optionalConfirmedPhrase) throws InvalidInputException, StorageFullException, IOException
    {
        backup(); //先备份,写档失败可以还原
        validateFeedback(feedback); //1. 两样都先检查完
        boolean newFeedback = findFeedbackIndex(feedback.getFeedbackId()) == -1;
        boolean newPhrase = false;
        if (optionalConfirmedPhrase != null) //phrase 是可选的 (用户可能不想保存句子)
        {
            validatePhrase(optionalConfirmedPhrase);
            if (!optionalConfirmedPhrase.getProfileId().equals(feedback.getProfileId()) || !optionalConfirmedPhrase.getPartnerId().equals(feedback.getPartnerId()))
            {
                throw new InvalidInputException("Feedback and phrase must belong to the same profile and partner.");
            }
            newPhrase = findPhraseIndex(optionalConfirmedPhrase.getPhraseId()) == -1;
        }
        if (newFeedback && feedbackCount >= MAX_FEEDBACK) //2. 两样的容量都先检查
        {
            throw new StorageFullException("Feedback storage is full (" + MAX_FEEDBACK + ").");
        }
        if (newPhrase && phraseCount >= MAX_PHRASES)
        {
            throw new StorageFullException("Phrase storage is full (" + MAX_PHRASES + ").");
        }
        int index = findFeedbackIndex(feedback.getFeedbackId()); //3. 全部过关才一起改,不会只存一半
        if (index != -1)
        {
            feedbacks[index] = feedback;
        }
        else
        {
            feedbacks[feedbackCount] = feedback;
            feedbackCount++;
        }
        if (optionalConfirmedPhrase != null)
        {
            putPhrase(optionalConfirmedPhrase);
        }
        commit();
    }
    public synchronized void appendAILog(String requestId, String profileId, String partnerId, String contextCode, String displayedReply) throws IOException, StorageFullException
    {
        appendAILogBatch(requestId, profileId, partnerId, contextCode, new String[] {displayedReply}); //一句 = 只有一格的 batch
    }
    public synchronized void appendAILogBatch(String requestId, String profileId, String partnerId, String contextCode, String[] displayedReplies) throws IOException, StorageFullException
    {
        // 同一个请求的 AI 回复一次写进 log: 要嘛全部写进去,要嘛一行都不留 (不会只记一半)
        // 只记录"要显示给用户的 AI 回复" + 时间/范围;绝对不记 API key 或 prompt
        if (displayedReplies == null || displayedReplies.length == 0) //没东西要写
        {
            return;
        }
        File folder = new File(dataFolder);
        if (!folder.exists() && !folder.mkdirs())
        {
            throw new IOException("Cannot create data folder: " + folder.getAbsolutePath());
        }
        File log = new File(folder, AI_LOG_FILE);
        boolean isNew = !log.exists(); //新档案要先写标头
        String newline = System.lineSeparator(); //Windows 是 \r\n,和 BufferedWriter.newLine() 一样
        long now = System.currentTimeMillis(); //同一批用同一个时间
        StringBuilder block = new StringBuilder(); //1. 先在内存把整批组好
        if (isNew)
        {
            block.append("#MyWords|1|AI_LOG").append(newline);
        }
        for (int i = 0; i < displayedReplies.length; i++)
        {
            block.append(RecordCodec.join(new String[] {String.valueOf(now), requestId, profileId, partnerId, contextCode, displayedReplies[i]})).append(newline);
        }
        byte[] bytes = block.toString().getBytes(StandardCharsets.UTF_8);
        if (log.length() + bytes.length > MAX_LOG_BYTES) //2. 整批放不下就一行都不写 (不偷偷删旧的)
        {
            throw new StorageFullException("AI log is full (5 MB). Please review or delete " + AI_LOG_FILE + ".");
        }
        long sizeBefore = log.length(); //记住原本多大,失败时切回去
        try (FileOutputStream out = new FileOutputStream(log, true)) //3. true = append 模式,整批一次写入
        {
            out.write(bytes);
        }
        catch (IOException e) //写到一半失败 -> 把写了一半的部分去掉,再丢出错误
        {
            undoPartialAppend(log, isNew, sizeBefore);
            throw new IOException("Could not write " + AI_LOG_FILE + ". No log rows were kept. (" + e.getMessage() + ")", e);
        }
    }
    private static void undoPartialAppend(File log, boolean wasNew, long sizeBefore)
    {
        if (wasNew) //原本没有这个档案 -> 直接删掉
        {
            log.delete();
            return;
        }
        try (RandomAccessFile file = new RandomAccessFile(log, "rw"))
        {
            file.setLength(sizeBefore); //把档案切回原本的长度
        }
        catch (IOException ignored) //连切回去都失败,只能交给上面的错误讯息
        {
        }
    }
    // ===================== delete: 删掉后,后面的往左移一格 =====================
    private void removePhraseAt(int index)
    {
        for (int i = index; i < phraseCount - 1; i++) //从被删的位置开始,把右边那格抄过来
        {
            phrases[i] = phrases[i + 1];
        }
        phrases[phraseCount - 1] = null; //最后一格现在是重复的,清空
        phraseCount--; //少了一格
    }
    private void removeFeedbackAt(int index)
    {
        for (int i = index; i < feedbackCount - 1; i++)
        {
            feedbacks[i] = feedbacks[i + 1];
        }
        feedbacks[feedbackCount - 1] = null;
        feedbackCount--;
    }
    public synchronized void deletePhrase(String profileId, String phraseId) throws InvalidInputException, IOException
    {
        backup(); //先备份,写档失败可以还原
        int index = findPhraseIndex(phraseId);
        if (index == -1 || !phrases[index].getProfileId().equals(profileId)) //不能删别人 profile 的句子
        {
            throw new InvalidInputException("Phrase not found for this profile: " + phraseId);
        }
        removePhraseAt(index);
        commit();
    }
    public synchronized void deleteFeedback(String profileId, String feedbackId) throws InvalidInputException, IOException
    {
        backup(); //先备份,写档失败可以还原
        int index = findFeedbackIndex(feedbackId);
        if (index == -1 || !feedbacks[index].getProfileId().equals(profileId))
        {
            throw new InvalidInputException("Feedback not found for this profile: " + feedbackId);
        }
        removeFeedbackAt(index);
        commit();
    }
    public synchronized String[][] loadBrowserRecords()
            throws IOException, InvalidInputException, StorageFullException
    {
        String[] lines = readDataLines("browser.txt", "BROWSER", MAX_BROWSER_RECORDS);
        String[][] result = new String[lines.length][];
        for (int i = 0; i < lines.length; i++)
        {
            result[i] = parseLine(lines[i], 10, "browser.txt", i);
        }
        return result;
    }

    public synchronized void saveBrowserRecords(String[][] records) throws IOException
    {
        writeDataFile("browser.txt", "BROWSER", encodeBrowserRecords(records));
    }

    private static String[] encodeBrowserRecords(String[][] records)
    {
        String[] lines = new String[records.length];
        for (int i = 0; i < records.length; i++)
        {
            lines[i] = RecordCodec.join(records[i]);
        }
        return lines;
    }

    public synchronized void deletePartner(String profileId, String partnerId)
            throws InvalidInputException, IOException
    {
        deletePartner(profileId, partnerId, null);
    }

    /** Publishes the contact deletion and its browser metadata together on ordinary I/O failures. */
    public synchronized void deletePartner(String profileId, String partnerId, String[][] browserRecords)
            throws InvalidInputException, IOException
    {
        getPartner(profileId, partnerId);
        backup();
        for (int i = phraseCount - 1; i >= 0; i--)
        {
            if (phrases[i].getPartnerId().equals(partnerId))
            {
                removePhraseAt(i);
            }
        }
        for (int i = feedbackCount - 1; i >= 0; i--)
        {
            if (feedbacks[i].getPartnerId().equals(partnerId))
            {
                removeFeedbackAt(i);
            }
        }
        int index = findPartnerIndex(partnerId);
        for (int i = index; i < partnerCount - 1; i++)
        {
            partners[i] = partners[i + 1];
        }
        partners[--partnerCount] = null;
        commit(browserRecords);
    }

    public synchronized void deleteProfileData(String profileId) throws IOException
    {
        // 删掉这个 profile 的所有句子和 feedback (profile 和 partner 本身保留)
        backup();
        for (int i = phraseCount - 1; i >= 0; i--) //倒着删: 删掉后左移不会跳过下一个
        {
            if (phrases[i].getProfileId().equals(profileId))
            {
                removePhraseAt(i);
            }
        }
        for (int i = feedbackCount - 1; i >= 0; i--)
        {
            if (feedbacks[i].getProfileId().equals(profileId))
            {
                removeFeedbackAt(i);
            }
        }
        commit();
    }
    // ===================== ID: 用现有最大编号 +1,不是用 count =====================
    private static int idNumber(String id, String prefix)
    {
        if (id == null || !id.startsWith(prefix) || id.length() == prefix.length()) //不是这个 prefix 的 ID
        {
            return -1;
        }
        String rest = id.substring(prefix.length()); //例如 "PH012" 去掉 "PH" -> "012"
        for (int i = 0; i < rest.length(); i++) //剩下的每个字都要是数字
        {
            if (!Character.isDigit(rest.charAt(i))) //例如 prefix "P" 遇到 "PH012" -> "H012" 不是数字,跳过
            {
                return -1;
            }
        }
        return Integer.parseInt(rest);
    }
    public synchronized String nextId(String prefix)
    {
        int max = 0;
        for (int i = 0; i < userCount; i++) //每个数组都扫一遍,找这个 prefix 最大的编号
        {
            max = Math.max(max, idNumber(users[i].getUserId(), prefix));
        }
        for (int i = 0; i < profileCount; i++)
        {
            max = Math.max(max, idNumber(profiles[i].getProfileId(), prefix));
        }
        for (int i = 0; i < partnerCount; i++)
        {
            max = Math.max(max, idNumber(partners[i].getPartnerId(), prefix));
        }
        for (int i = 0; i < phraseCount; i++)
        {
            max = Math.max(max, idNumber(phrases[i].getPhraseId(), prefix));
        }
        for (int i = 0; i < feedbackCount; i++)
        {
            max = Math.max(max, idNumber(feedbacks[i].getFeedbackId(), prefix));
        }
        String number = String.valueOf(max + 1); //下一个编号
        while (number.length() < 3) //补 0: 7 -> "007"
        {
            number = "0" + number;
        }
        return prefix + number; //例如 "PH" + "008" = "PH008"
    }
}
