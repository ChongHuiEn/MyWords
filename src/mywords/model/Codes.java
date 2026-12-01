/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package mywords.model;
public class Codes
{
    // Owner: Role A. 全组共用的 code 常量 + 检查方法 (INTEGRATION.md §1)
    public static final String[] CONTEXTS = {"FAMILY", "FRIENDS", "HEALTHCARE", "OTHERS"}; //对话场景
    public static final String[] DECISIONS = {"APPROVE", "EDIT", "REJECT"}; //用户对候选句的决定
    public static final String[] REASONS = {"NONE", "WRONG_MEANING", "WRONG_TONE", "WRONG_PERSON_CONTEXT", "OTHER_UNSURE", "UNNATURAL"}; //拒绝原因 (UNNATURAL = 听起来不自然, D11 加在最后,旧的号码不变)
    public static final String SOURCE_LOCAL = "LOCAL"; // Reviewed local hybrid phrase
    public static final String SOURCE_AI = "AI"; //候选句来自 AI
    public static final String SOURCE_SAVED = "SAVED"; //候选句来自已保存的 phrase
    public static final String SOURCE_BUILTIN = "BUILTIN"; //离线第 3 层: 内建常用句子库 (D11)
    public static final String SOURCE_KEYWORDS = "KEYWORDS"; //离线第 4 层: 直接用用户原本的关键词 (D11)
    public static boolean isValid(String code, String[] allowed)
    {
        if (code == null) //null 直接当作不合法
        {
            return false;
        }
        for (int i = 0; i < allowed.length; i++) //用 loop 逐个比较,不用 Collections
        {
            if (allowed[i].equals(code)) //完全一样 (大小写也要一样) 才算
            {
                return true;
            }
        }
        return false; //找完都没有 = 不合法
    }
}
