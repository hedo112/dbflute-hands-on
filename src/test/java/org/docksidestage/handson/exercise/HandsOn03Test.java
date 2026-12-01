package org.docksidestage.handson.exercise;



import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.annotation.Resource;

import org.dbflute.cbean.result.ListResultBean;
import org.dbflute.cbean.result.PagingResultBean;
import org.docksidestage.handson.dbflute.exbhv.MemberBhv;
import org.docksidestage.handson.dbflute.exbhv.MemberSecurityBhv;
import org.docksidestage.handson.dbflute.exentity.Member;
import org.docksidestage.handson.dbflute.exentity.MemberSecurity;
import org.docksidestage.handson.dbflute.exentity.MemberStatus;
import org.docksidestage.handson.unit.UnitContainerTestCase;
import org.docksidestage.handson.dbflute.exbhv.PurchaseBhv;
import org.docksidestage.handson.dbflute.exentity.Purchase;
import org.dbflute.cbean.scoping.SpecifyQuery;
import org.docksidestage.handson.dbflute.cbean.PurchaseCB;

/**
 * @author harukaedo
 */
public class HandsOn03Test extends UnitContainerTestCase {

    @Resource
    private MemberBhv memberBhv;
    @Resource
    private MemberSecurityBhv memberSecurityBhv;
    @Resource
    private PurchaseBhv purchaseBhv;

    /*
    Silverストレッチ①
    会員名称がSで始まる1968年1月1日以前に生まれた会員を検索
    - 会員ステータスも取得する
    - 生年月日の昇順で並べる
    - 会員が1968/01/01以前であることをアサート(※"以前" の解釈は、"その日ぴったりも含む" で。)
     */
    public void test_memberNameStartsWithSAndBirthdateBefore19680101() throws Exception {
        // Arrange
        //会員の検索条件であり、会員名称と生年月日を指定するための変数を用意しておく
        String prefix = "S";
        // #1on1: 1968/1/1 自体が birthdate そのものか？話 (2026/05/29)
        // 概念力の話。遵守性は高い方が良いですよ。
        //0601修正メモ
        //検索の起点となる生年月日なので命名を少し変える
        //birthdateからtargetBirthdateに変える。targetBirthdateの方が、検索の起点となる日付であることがわかりやすいと思う。
        LocalDate targetBirthdate = LocalDate.of(1968, 1, 1);
        //Dateがたくさんある！😭
        //java.sql.Dateかと思ったらコンパイルエラーになった
        // #1on1: java.util.Date, java.sql.Date とパッケージ違いの同名クラス (2026/05/29)
        // 補完ノイズ。ほとんど util.Date しか使わないのに。
        // packageでユニークにしても、クラス名である程度のユニーク性が欲しい話。
        // DBのテーブル名とカラム名での例のお話。MEMBER_NAME? or NAME?
        //
        // #1on1: 一方で、java.util.Dateは古いクラスで、今はLocalDateを使っている。
        // これは、java.util.Date系のクラスが残念な実装になっててみんなイヤだったので...
        // 新しく作り直したLocalDateが登場。でも古いクラスは消せないので残っている。
        // (Javaは(できるだけ)互換性をキープすることをポリシーとしている)
        // (Javaのオフィシャル自体もそういう冒険をしちゃうもの)

        // Act
        //&検索なので、orはつけない
        //複数検索なのでListで取得
        ListResultBean<Member> memberList = memberBhv.selectList(cb -> {
            // done edo setupSelectはselect句のメソッドなので、一番上に定義したい by jflute (2026/05/29)
            // これはDBFluteの提案的慣習で、別に必須ではないけど、みんながそうやれば可読性が良くなる。
            //会員ステータスも取得する
            //0601修正メモ:setupSelectは、select句のためのjoinなので、基本的には一番上に定義する
            cb.setupSelect_MemberStatus();
            //セクション２でやったように曖昧検索
            cb.query().setMemberName_LikeSearch(prefix, op -> op.likePrefix());
            //生年月日が指定した日付よりも下であることを条件に加える
            cb.query().setBirthdate_LessEqual(targetBirthdate);
            cb.query().addOrderBy_Birthdate_Asc();
        });

        // Assert
        assertFalse(memberList.isEmpty());
        for (Member member : memberList) {
            // done edo 複数 get...() している箇所を変数化してみましょう。変数名いい感じに by jflute (2026/05/29)
            //0601修正メモ
            //memberNameとmemberBirthdateという変数を用意してlogやアサートで使うようにした
            // #1on1: assertを目視確認するために、log()を自由に出しても良い (2026/05/29)
            String memberName = member.getMemberName();
            LocalDate memberBirthdate = member.getBirthdate();
            log(memberName, memberBirthdate);

            assertTrue(memberName.startsWith(prefix));
            //該当日も含めるので0以下であることをアサート
            assertTrue(memberBirthdate.compareTo(targetBirthdate) <= 0);
            // done edo getMemberStatus()はJavaDoc見るとnullを戻さないので意味のないアサートになってる by jflute (2026/05/29)
            //0601修正メモ
            //assertNotNullは常に成功してしまうので、assertTrueの方に変えて、OptionalEntityがemptyじゃないことをチェックするようにした
            // assertNotNull(member.getMemberStatus());
            // 「会員ステータスを取得したか？」の判定手段がnullではないということ。
            // OptionalEntity がemptyか？emptyじゃないか？で判定しないといけない。
            // #1on1: UnitTestのアサートを書く時の慣習、いっかい落としてアサート自体を確認しましょう (2026/05/29)
            //assertNotNull(member.getMemberStatus());
            assertTrue(member.getMemberStatus().isPresent());
        }
    }

    /*
    Silverストレッチ②
    会員ステータスと会員セキュリティ情報も取得して会員を検索
    - 若い順で並べる。生年月日がない人は会員IDの昇順で並ぶようにする
    - 会員ステータスと会員セキュリティ情報が存在することをアサート
    ※カージナリティを意識しましょう
     */
    //若い順に並べた会員と、会員IDない人はどっちを先に並べるのか
    //特段定義されていないが、生年月日がNullという扱いにして最後に持ってくるようにする
    //イメージ→　年齢層（低）→ 年齢層（高）→　生年月日がない人
    public void test_memberWithMemberStatusAndMemberSecurity() throws Exception {
        // Arrange
        //特に定義は必要なさそう

        // Act
        //複数検索なのでListで取得
        ListResultBean<Member> memberList = memberBhv.selectList(cb -> {
            // TODO jflute 次回1on1, カージナリティ (2026/05/29)
            //会員のステータスとセキュリティ情報を取得する
            cb.setupSelect_MemberStatus();
            cb.setupSelect_MemberSecurityAsOne();
            // #1on1: 第一ソートキーだけでは、ユニークに並ばない話 (2026/05/29)
            // 同じ生年月日の会員同士は、どう並べればいいの？問題。
            // ユニークにならないと何が良くないか？ → 検索のたびに順序が変わる可能性
            // 画面としては、データが変わってないのに見た目が変わるってあまりUI的に良くない。
            // だからこそ第二ソートキーがある。(固定化のためだけの最後PKソートってこともある)
            //若い順＝生年月日新しい降順で並べる.最後にnullを持ってくる
            cb.query().addOrderBy_Birthdate_Desc().withNullsLast();
            //生年月日がない人は会員IDの昇順で並ぶようにする
            cb.query().addOrderBy_MemberId_Asc();
        });

        // Assert
        assertFalse(memberList.isEmpty());
        for (Member member : memberList) {
            // done edo assertになってない (null検査ではない) by jflute (2026/05/29)
            //0601修正メモ
            //assertNotNullは常に成功してしまうので、assertTrueの方に変えて、OptionalEntityがemptyじゃないことをチェックするようにした
            // assertNotNull(member.getMemberStatus());
            // assertNotNull(member.getMemberSecurityAsOne());
            assertTrue(member.getMemberStatus().isPresent());
            assertTrue(member.getMemberSecurityAsOne().isPresent());
        }
    }

    /*
    Silverストレッチ③
    会員セキュリティ情報のリマインダ質問で2という文字が含まれている会員を検索
    - 会員セキュリティ情報のデータは不要
    - (Actでの検索は本番でも実行されることを想定し、テスト都合でパフォーマンス劣化させないこと)
    - リマインダ質問に2が含まれていることをアサート
    - アサートするために別途検索処理を入れても誰も文句は言わない
     */
    public void test_reminderQuestion_contains_2() throws Exception {
        // Arrange
        //リマインダ質問に2が含まれていることをアサートするための変数を用意しておく
        String containsStr = "2";

        // Act
        //複数検索なのでListで取得
        ListResultBean<Member> memberList = memberBhv.selectList(cb -> {
            // #1on1: where句のためのjoin (無駄なデータは取ってこない) (2026/05/29)
            // joinというのは、基本的には何かの目的を達成するための手段。
            // select句のためのjoin, where句のためのjoin, order by句のためのjoin
            // joinだけして嬉しいことはそんなにない。(文法的には色々できるけど基本的には)
            //
            //会員セキュリティ情報のリマインダ質問で2という文字が含まれている会員を検索
            cb.query().queryMemberSecurityAsOne().setReminderQuestion_LikeSearch(containsStr, op -> op.likeContain());
        });

        // Assert
        //一回りマインドの質問が含まれているものを全件持ってきて、そこからフィルタリングして２を見つけたい
        assertFalse(memberList.isEmpty());
        for (Member member : memberList) {
            // done edo トレーニング: MEMBERをもっかい検索する必要はなく... by jflute (2026/05/29)
            // 会員セキュリティだけを検索するようにしてみましょう。memberSecurityBhv を連れてきて...
            //0601修正メモ
            //memberBhvを使用するのではなく、memberSecurityBhvを使用して、会員セキュリティ情報だけを検索するようにした
            //会員セキュリティ情報のリマインダ質問で2という文字が含まれている会員を検索
            //behaviorは、memberBhrしか使えないと勘違いしていた
            //色々あるんだなと勉強になった
            //会員セキュリティ情報のデータは不要なので、別途検索処理を入れる
            // Member memberWithSecurity = memberBhv.selectEntityWithDeletedCheck(cb -> {
            //     cb.query().setMemberId_Equal(member.getMemberId());
            //     cb.setupSelect_MemberSecurityAsOne();
            // });
            MemberSecurity memberSecurity = memberSecurityBhv.selectEntityWithDeletedCheck(cb -> {
                cb.query().setMemberId_Equal(member.getMemberId());
            });
            //別途処理をした上でアサートする
            // String reminderQuestion = memberWithSecurity.getMemberSecurityAsOne().get().getReminderQuestion();
            // assertTrue(reminderQuestion.contains(containsStr));
            String reminderQuestion = memberSecurity.getReminderQuestion();
            assertTrue(reminderQuestion.contains(containsStr));
        }
    }

    /*
    Goldストレッチ④
    会員ステータスの表示順カラムで会員を並べて検索
    - 会員ステータスの "表示順" カラムの昇順で並べる
    - 会員ステータスのデータ自体は要らない
    - その次には、会員の会員IDの降順で並べる
    - 会員ステータスのデータが取れていないことをアサート
    - 会員が会員ステータスごとに固まって並んでいることをアサート (順序は問わない)
     */
    public void test_orderByMemberStatusDisplayOrder() throws Exception {
        // Arrange
        //並び替えだけなので、特に定義は必要なさそう

        // Act
        //複数検索なのでListで取得
        ListResultBean<Member> memberList = memberBhv.selectList(cb -> {
            //会員ステータスの "表示順" カラムの昇順で並べる
            //会員ステータスの "表示順" カラムの昇順で並べる
            //会員ステータスの "表示順" カラムの昇順で並べる
            cb.query().queryMemberStatus().addOrderBy_DisplayOrder_Asc();
            //会員の会員IDの降順で並べる
            cb.query().addOrderBy_MemberId_Desc();
        });

        // Assert
        assertFalse(memberList.isEmpty()); //空確認
        //固まって並ぶ　＝　同じステータスが連続したブロックで現れる。一度途切れたら違うステータスになっている
        //(例)　FML FML WDL WDL PRVの場合は、固まっているものをアサートしてると言える
        //(例)　FML WDL FMLの場合は、固まっているものをアサートしてると言えない
        //内容を細かく見なくても、同じものがブロックになっているかだけを見れば良い
        //→ステータスが切り替わるところを回数としてカウント＝ステータス種類数となる

        //出てきた会員ステータスの種類を記録
        Set<String> memberStatusSet = new HashSet<>();
        //ステータスの切り替わり回数を数えるための変数
        int switchCount = 0;
        //前の会員ステータスを覚えておくための変数
        String previousStatusCode = null;
        for (Member member : memberList) {
            //会員ステータスのデータが取れていないことをアサート
            //取れてないことを確認したいので、assertFalseにする
            assertFalse(member.getMemberStatus().isPresent());

            //会員ステータスのコードを取得
            String statusCode = member.getMemberStatusCode();
            //ステータスが切り替わるところを回数としてカウント＝ステータス種類数となる
            if (!statusCode.equals(previousStatusCode)) {
                switchCount++;
            }
            // done edo previousStatusCodeの更新と並べて、事務手続きは寄せちゃった方が by jflute (2026/06/05)
            // done edo previousのニュアンスを1ループ前という解釈にして、ifの外に出した方が読み手は楽 by jflute (2026/06/05)
            // 出てきた会員ステータスの種類を記録
            memberStatusSet.add(statusCode);
            previousStatusCode = statusCode;
            //0927memo
            // memberStatusSet.add(statusCode);とpreviousStatusCode = statusCodeを並べて、ループの外に出した。
        }
        // 会員が会員ステータスごとに固まって並んでいることをアサート
        // 切り替わった数＝ステータスの種類数であることをアサートすれば、固まっていることの確認になる
        assertEquals(memberStatusSet.size(), switchCount);

        // #1on1: カーソル検索から派生して、ここでも二種類以上は存在していることを保証した方が良い (2026/12/01)
        // switchCount が最初のnullとAの間もカウントしているので、2以上でチェックする。
        assertTrue(switchCount >= 2);

        // #1on1: 別の考え方 (2026/06/05)
        // 切り替わるタイミングで、今まですでに登場してきたステータスが新しく登場したらOUT
        // A A B B C C
        // A A B B A C C
        /*
        if (!statusCode.equals(previousStatusCode)) {
        assertFalse(memberStatusSet.contains(statusCode));
         */
        // 特徴の差はある。早いチェック、変数が少なくなる。
        // 逆に、どのくらい固まってないのか？を知るには、えどさんのやり方じゃないと。
        // プログラミング的発想か？データ分析的発想か？
        //
        // ぼくらは例外です。
    }

    /*
    Goldストレッチ⑤
    生年月日が存在する会員の購入を検索
    - 会員名称と会員ステータス名称と商品名を取得する(ログ出力)
    - 購入日時の降順、購入価格の降順、商品IDの昇順、会員IDの昇順で並べる
    - OrderBy dがたくさん追加されていることをログで目視確認すること
    - 購入に紐づく会員の生年月日が存在することをアサート
    */
    //
    public void test_existsBirthdateMemberPurchase() throws Exception {
        // Arrange
        // 特定のものでもないので、特に定義は必要なさそう

        // Act
        // 複数指定になるので、Listで取得する
        ListResultBean<Purchase> purchaseList = purchaseBhv.selectList(cb -> {
            // select句たち
            // 会員の名称・ステータス名称を取得するためにセットする(select句たち)
            cb.setupSelect_Member().withMemberStatus();
            // 購入した商品名も取得したいので、セットする
            cb.setupSelect_Product();
            // where句たち
            // 会員の生年月日が存在することを条件に加える
            cb.query().queryMember().setBirthdate_IsNotNull();
            // done haru select句たち、where句たち、のコメントがあるから "order by句たち" も欲しいですね(^^ (2026/08/19)
            //0824修正メモ: order by句たちのコメントを追加した
            // order by句たち
            // 購入日時の降順、購入価格の降順、商品IDの昇s順、会員IDの昇順で並べる
            cb.query().addOrderBy_PurchaseDatetime_Desc();//購入日時の降順
            cb.query().addOrderBy_PurchasePrice_Desc();//購入価格の降順
            cb.query().addOrderBy_ProductId_Asc();//商品IDの昇順
            cb.query().addOrderBy_MemberId_Asc();//会員IDの昇順
        });
        // #1on1: haru質問: setupSelect_...()とquery...()をテーブル同士でくっつけるか？ (2026/08/04)
        //
        // Effective ConditionBean | DBFlute
        // https://dbflute.seasar.org/ja/manual/function/ormapper/conditionbean/effective.html#implorder
        //
        // 実装順序は、データの取得、絞り込み、並び替え
        // DBFluteの決まり(提案)としては、もう目的ごとに書くようにしている。
        //
        // setupSelect_とquery...は、目的として全然別物で、
        // どちらか片方だけになることもある。
        // order byのことも考えると、テーブル単位で合わせることに無理が出てくるので、
        // 目的ごとに集めるのが自然で、SQLのイメージにも合う。
        //
        // 一方で、SpecifyColumnはSetupSelectに合わせる。
        // それは、SpecifyColumnはSetupSelectに属する機能だから。
        // select句に関する制御という意味で目的が同じだから。

        // #1on1: jflute質問: Slackの隣の絵文字はどうやってるのか？ (2026/08/04)
        // statusで絵文字使えること教えてもらった。

        // Assert
        assertFalse(purchaseList.isEmpty()); // 空チェック
        for (Purchase purchase : purchaseList) {

            // 会員名称と会員ステータス名称と商品名を取得する(ログ出力)
            //
            // done haru 同じgetがだいぶ繰り返されてコードが膨れて少々みづらいので... (2026/08/19)
            // 例えば、Member は member変数として抽出してみてください。
            // e.g.
            //  ... = purchase.getMember().get().getMemberName();
            //  ↓
            //  Member member = purchase.getMember().get();
            //  String memberName = member.getMemberName();
            //  String memberStatusName = member.getMem...
            //
            // VSCodeで、purchase.getMember().get()の部分を選択して、command + . (dot) を押して、
            // "Extract to local variable" とか使うと、比較的簡単にできるのでぜひ試してみてください。
            //
            // 0824修正メモ: Member member = purchase.getMember().get();を追加して、memberNameとmemberStatusNameの取得を変更した
            // #1on1: 大事な行、ここだとlog()で何を出しているのか？がパッとわかるようにが大事 (2026/09/22)
            // 行はすべてフラットな扱いではなく、ここぞって行は力を入れて見やすくする。
            Member member = purchase.getMember().get();
            String memberName = member.getMemberName();
            String memberStatusName = member.getMemberStatus().get().getMemberStatusName();
            String productName = purchase.getProduct().get().getProductName();
            log(memberName, memberStatusName, productName);

            // 購入に紐づく会員の生年月日が存在することをアサート
            // done done haru assertNotNull()というnullチェック専用のメソッドがあるのでそちらを使ってみましょう (2026/08/19)
            //assertTrue(member.getBirthdate() != null);
            // 0824修正メモ: assertNotNull()を使ってnullチェック。否定でアサートしなくても良くなった。
            assertNotNull(member.getBirthdate());
        }
    }

    // #1on1: 日常会話でのx日までのブレのお話 (2026/09/22)
    /*
    Goldストレッチ⑥
    2005年10月の1日から3日までに正式会員になった会員を検索
    - 画面からの検索条件で2005年10月1日と2005年10月3日がリクエストされたと想定して...
    - Arrange で String の "2005/10/01", "2005/10/03" を一度宣言してから日時クラスに変換し...
    - 自分で日付移動などはせず、DBFluteの機能を使って、そのままの日付(日時)を使って条件を設定
    - 会員ステータスも一緒に取得
    - ただし、会員ステータス名称だけ取得できればいい (説明や表示順カラムは不要)
    - 会員名称に "vi" を含む会員を検索
    - 会員名称と正式会員日時と会員ステータス名称をログに出力
    - 会員ステータスがコードと名称だけが取得されていることをアサートd
    - 会員の正式会員日時が指定された条件の範囲内であることをアサート

    ※修行++: 実装できたら、こんどはスーパークラスのメソッド
    adjustMember_FormalizedDatetime_...() を使って、
    10月1日ジャスト(時分秒なし)の正式会員日時を持つ会員データを作成してテスト実行してみましょう。
    もともと一件しかなかった検索結果が「二件」になるはずです。
     */
    // done haru 境界値のテストのために、↑のadjustメソッドを使ってみましょう by jflute (2026/09/22)
    // デフォルトで入っているデータは「ある程度のケースを表現したデータ」なので、
    // 既存のデータを一時的に修正(DB更新)して、都合の良いデータに書き換えてテストを実行すると良い。
    // (「デフォルトのデータ + その場更新で作るデータ」のハイブリッド)
    // 修行++: 境界値(10/1ジャスト)の正式会員日時を持つ会員データを検証用に作成する
    // 導入すると、会員名称に "vi" を含んだ2005/10/01 00:00:00.000の正式会員日時を持つ会員データが作成されるはず
    // StojkovicとMijatovicの2件になった
    public void test_officialMemberDatetimeBetween20051001And20051003() throws Exception {
        // done haru UnitTestを実行すると例外で落ちてしまいます by jflute (2026/08/25)
        // 0901修正メモ: アサートする時に、specifyで指定していないカラムを取得しようとしていたので、例外処理になってしまっていた。（assertNull(member.getMemberStatus().get().getDisplayOrder());）
        // 指定されていないカラムかどうかみたいなことを確認したいのでカラム設定の履歴にdisplayOrder（今回絞り込みが不要になっているもの）が含まれていないことを確認するように変更した
        // Arrange
        // 絞りたい日時を用意 (FORMALIZED_DATETIMEはLocalDateTime型なので、最初からLocalDateTimeで作る)
        // done haru [軽い提案] Start/End ではなく Begin/End の方を使うのはどうでしょう？ (2026/08/25)
        // ぼくの好みもありますが、リーダブルコードでは Begin/End が紹介されているようなので合わせてもいいかなと、
        // // 【リーダブルコード】リーダブルコード第３・４章を読んでみた
        // https://zenn.dev/student_blog/articles/b4875973209a35
        // // コードを分かりやすく・相手に理解できるようにするテクニック【リーダブルコード】
        // https://qiita.com/Daara_y/items/2ad4c13ca82f2af83bee
        // ぼくは単純に変数とかメソッドとかカラムとかがアルファベット順で並べた時にBeginが先に来るので直感的という理由ですが^^
        // 0901memo: startとendの方が、beginとendよりも、馴染みがあるのでついつい使用仕してしまっていました🙇
        // リーダブルコードもう一回読み直しま🙇
        // 0901修正メモ: beginとendに変数名を変更した
        LocalDateTime targetBeginDatetime = LocalDateTime.of(2005, 10, 1, 0, 0);
        LocalDateTime targetEndDatetime = LocalDateTime.of(2005, 10, 3, 0, 0);
        // 会員名称に "vi" を含む会員を検索するための変数を用意
        String containsStr = "vi";
        adjustMember_FormalizedDatetime_FirstOnly(targetBeginDatetime, containsStr);

        // Act
        // 複数指定になるので、Listで取得する
        ListResultBean<Member> memberList = memberBhv.selectList(cb -> {
            // select句たち
            // 会員ステータスも一緒に取得するためにセットする
            cb.setupSelect_MemberStatus();
            // 会員ステータスは名称だけあれば良いので、名称カラムだけをspecify
            // specifyについてhttps://dbflute.seasar.org/ja/manual/function/ormapper/conditionbean/specify/specifycolumn.html
            cb.specify().specifyMemberStatus().columnMemberStatusName();
            // where句たち
            // 会員名称に "vi" を含む会員を検索するための条件を設定
            cb.query().setMemberName_LikeSearch(containsStr, op -> op.likeContain());
            // 2005年10月の1日から3日までに 正式会員になった会員を検索するための条件を設定
            cb.query().setFormalizedDatetime_FromTo(targetBeginDatetime, targetEndDatetime, op -> op.compareAsDate());
        });

        // Assert
        // _/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/
        // done haru 細かいですが、ここに空チェックと書いて、直後に空行もないと、forも合わせて空チェック？って見えてしまうので... by jflute (2026/08/25)
        // このくらいであれば、横のスラスラコメントに書くのはどうでしょう？
        // e.g.
        //  assertFalse(memberList.isEmpty()); // 空チェック
        //  for (Member member : memberList) {
        //  ...
        // 長いコメントになるときは使えませんが、横のスラスラコメントうまく活用してみてください。
        // _/_/_/_/_/_/_/_/
        // 0901修正メモ: 誤解を生まないように空チェックのコメントを横に書くように変更した
        assertFalse(memberList.isEmpty()); // 空チェック
        for (Member member : memberList) {
            // 会員名称と正式会員日時と会員ステータス名称をログに出力
            String memberName = member.getMemberName();
            //0927修正メモ
            //ここも元々のメソッド名がofficialになっていたため概念を揃えるためにformalizedMemberDatetimeに変更する
            LocalDateTime formalizedMemberDatetime = member.getFormalizedDatetime();
            MemberStatus memberStatus = member.getMemberStatus().get();
            String memberStatusName = member.getMemberStatus().get().getMemberStatusName();
            log(memberName, formalizedMemberDatetime, memberStatusName);

            // 会員ステータスがコードと名称だけが取得されていることをアサート
            // 0824メモ: assertTrueの方をassertNotNullに変えて、OptionalEntityがemptyじゃないことをチェックするようにした
            // assertTrue(member.getMemberStatus().get().getMemberStatusCode() != null);
            // asserTrue(member.getMemberStatus().get().getMemberStatusCode() != null);
            // asserTrue(member.getMemberStatus().get().getMemberStatusCode() != null);
            // done haru ここも、MemberStatus の get は、変数に抽出してコードをすっきりさせましょう by jflute (2026/08/25)
            // 該当箇所を選択して command+. (ドット) でクイックfixのメニューを出して、Extract to local variable
            // (replace all じゃない方が安定するのでそっちの方が無難。他の行はコピペで対応)
            // 0927修正メモ
            // memberStatus変数を用意して、member.getMemberStatus().get()の取得をまとめた
            assertNotNull(memberStatus.getMemberStatusCode());
            assertNotNull(memberStatus.getMemberStatusName());
            assertFalse(memberStatus.myspecifiedProperties().contains("displayOrder"));
            // assertNull(memberStatus.getDisplayOrder()); ここが原因で例外になってしまっていた
            // #1on1: specifyがチェックできる仕組み、とその理由 (2026/09/22)
            // 仕組みへの意識。
            // FunCustodialクラスとは？ FunCustodialとは？
            //
            /*
             * Non-specified column was accessed.
             *
             * [Advice]
             * To get non-specified column from entity is not allowd.
             * #nonSpecifiedColumn_access
             * Non-specified means using SpecifyColumn but the column is non-specified.
             * Mistake? Or specify the column by your condition-bean if you need it.
             * For example:
             * (x):
             * memberBhv.selectEntity(cb -> {
             * cb.specify().columnMemberName();
             * cb.query().set...
             * }).alwaysPresent(member -> {
             * ... = member.getMemberName();
             * ... = member.getBirthdate(); // *NG: exception
             * });
             * (o):
             * memberBhv.selectEntity(cb -> {
             * cb.specify().columnMemberName();
             * cb.specify().columnBirthdate(); // *Point
             * cb.query().set...
             * }).alwaysPresent(member -> {
             * ... = member.getMemberName();
             * ... = member.getBirthdate(); // OK
             * });
             *
             * While, reluctantly you need to get the column without change conditions,
             * you can enable non-specified column access by the condition-bean option.
             * The method is cb.enable...()
             */

            // 会員の正式会員日時が指定された条件の範囲内であることをアサート
            assertTrue(formalizedMemberDatetime.toLocalDate().compareTo(targetBeginDatetime.toLocalDate()) >= 0);
            assertTrue(formalizedMemberDatetime.toLocalDate().compareTo(targetEndDatetime.toLocalDate()) <= 0);
        }
    }
    // #1on1: $質問: lessThanとかgreaterThanとかわかりにくいんですけど(怒) sby haru (2026/08/25)
    // (怯えながら...) まあ慣れもあるけど、ぼくの場合は &gt; &lt; で鍛えられた。HTMLにもあるくらいなのでわりと汎用的ですごめんなさい by jflute

    /*
     * Platinumストレッチ⑦
     * 正式会員になってから一週間以内の購入を検索
     * - 会員と会員ステータス、会員セキュリティ情報も一緒に取得
     * - 商品と商品ステータス、商品カテゴリ、さらに上位の商品カテゴリも一緒に取得
     * - 上位の商品カテゴリ名が取得できていることをアサート
     * - 購入日時が正式会員になってから一週間以内であることをアサート
     */
    //1週間の定義はどうするか？
    //時間までみる。かっきり、7日後の同時刻まで
    // done haru これをやってみてください by jflute (2026/09/22)
    /*
    ※修行++: 実装できたら、こんどはスーパークラスのメソッド
    adjustPurchase_PurchaseDatetime_...() を呼び出し、
    調整されたデータによって検索結果が一件増えるかどうか確認してみましょう。
    もし増えないなら、なぜ増えないのか？しっかり分析して、
    コード上のコメントで分析結果を書き出してみましょう。d
    そして、一週間以内という解釈を無理のない程度に変えて、増えるようにしてみましょう。
    もともと増えたのであれば、なぜ増えたのか？が把握できていたらOKです。
     */
    public void test_purchaseWithinOneWeek() throws Exception {
        // Arrange
        // 特定のものでもないので、特に定義は必要なさそう
        // 0825memo: columQueryする中で長くなりそうなのでやっぱり定義する
        // #1on1: こう言うふうに関数化したやり方も見やすくていいね。 (2026/09/22)
        // done haru 全く一緒なのであれば、officialという新しい概念を作らず、素直にformalizedを使った方が無難 by jflute (2026/09/22)
        // (本当に、FormalizedDatetimeとちょっとニュアンス違う概念が生まれたのであれば良いけど)
        // 0927修正メモ
        // 上記TODOと下のTODO(なので、officialMemberDatetime → oficialMemberDatetimeCol とか by jflute (2026/09/22))を踏まえて、
        // officialMemberDatetimeからformalizedMemberDatetimeColに変数名を変更した.d
        //
        // 正式会員になった日
        SpecifyQuery<PurchaseCB> formalizedMemberDatetimeCol = colCB -> colCB.specify().specifyMember()
                .columnFormalizedDatetime();
        // 購入日時
        SpecifyQuery<PurchaseCB> purchaseDatetime = colCB -> colCB.specify().columnPurchaseDatetime();
        // 修行++: データを調整してくれるメソッドを用意する
        adjustPurchase_PurchaseDatetime_fromFormalizedDatetimeInWeek();
        // 0927memo
        // adjustPurchase_PurchaseDatetime_fromFormalizedDatetimeInWeekを呼び出しても検索結果は増えなかった。
        // なぜか？
        // adjustPurchase_PurchaseDatetime_fromFormalizedDatetimeInWeekの中身を見てみた
        // HandyDate handyDate = new HandyDate(adjustedMember.getFormalizedDatetime(),
        // getUnitTimeZone());
        // LocalDateTime movedDatetime = handyDate.addDay(7).moveToDayTerminal().moveToSecondJust().getLocalDateTime();
        // handyDate.addDay(7).moveToDayTerminal().moveToSecondJust().getLocalDateTime();で7日間足した後に1日の最後の時間に調整されている
        // 今回のクエリでは、7日後の同時刻までしか元々みてなかったため、7日後の168時間過ぎたものはヒットせず検索結果は増えなかったと考える。
        // 増やすために
        // 1週間の定義を変更する
        // Before: 7日後の同時刻まで
        // After: 7日後の23:59:59まで(8日後の00:00:00になったらアウト)
        //
        // #1on1: (2026/10/06)
        // 10/3                    10/10     10/11
        //  13h                      0h  13h   0h
        //   |                       |    |    |
        //   |       D               | I  |    | P
        // A |                       |H  J|L   |O
        //   |C                  E   G    K    N
        //   B                      F|    |   M|
        //   |                       |         |
        //
        // 期間の均等さよりも、何泊したのか？が重要なシステムもあるかも。
        // lessEqual, lessThanの重要性
        //
        // 業務の内容によっては、重大な事故にもなりかねない。
        // なので、日付系の厳密性というのは、開発者にとって大事なこと。
        //
        //
        // #1on1: 漠然読みのお話、ふたたび (2026/10/06)
        // 漠然読みは、頭の中で目次を作る行為に等しい。目次があれば当たりを見つけられる。
        //
        // $プルリクのレビューワーになったとき、ポイントがわからない、漠然読みがつながる？
        // yes, 漠然読みで構造把握して全体像を見れる状態を最初に作ってレビューしてあげる。
        // ログも同じ話。実行ログを一緒に追ってみた。

        // Act
        // 複数指定になるので、Listで取得する
        ListResultBean<Purchase> purchaseList = purchaseBhv.selectList(cb -> {
            // select句たち
            // 会員と会員ステータス、会員セキュリティ情報も一緒に取得するためにセットする(select句たち)
            cb.setupSelect_Member().withMemberStatus();
            cb.setupSelect_Member().withMemberSecurityAsOne();
            // 商品と商品ステータスも一緒に取得するためにセットする(select句たち)
            cb.setupSelect_Product().withProductStatus();
            // 商品カテゴリと、さらにその上位の商品カテゴリーも一緒に取得するためにセットする(select句たち)
            cb.setupSelect_Product().withProductCategory().withProductCategorySelf();

            // where句たち
            // _/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/_/
            // #1on1: 確かに正式会員になってからの購入して取ってないので、正式会員にはなっているだろう (2026/09/22)
            // 今現在正式会員かどうかは問われていないので、退会会員になっちゃってる会員の購入もあるかも。
            // done haru なので、↓のコメントに書いてある条件は設定してはいけない。 by jflute (2026/09/22)
            // ただ、実際の実装は、↓のコメント通りに実装されているわけではないので、致命的な業務ミスにはなっていない。
            // でも冗長ではあるので削除した方が良い。
            // (つまり、二つツッコミがあった。コメント上の条件の話と、実際のコードの話)
            // 0927修正メモ
            // cb.query().queryMember().setFormalizedDatetime_IsNotNull();をコメントアウト
            // _/_/_/_/_/_/_/_/
            // 会員が正式会員になっていることを条件に設定
            //  → #1on1 実際には、正式会員日時が存在するかどうか？という条件になっている (2026/09/22)
            //    正式会員日時が存在してたとしても、現在正式会員かどうかはわからない。
            // cb.query().queryMember().setFormalizedDatetime_IsNotNull();
            // 購入日時が正式会員になってから一週間以内であることを条件に加える
            // 0825の宿題
            // 考え方
            // 正式会員になった日　＜= 商品購入日時　<= 正式会員になった日 + 7日(時間込み)
            // ex) 2026-08-24 21:00に会員になり、 そこから2026-08-31 21:00までに商品を購入したものを検索
            // colum同士を比較したいときは、ColumnQueryを使うらしい
            // https://dbflute.seasar.org/ja/manual/function/ormapper/conditionbean/query/columnquery.html
            // 比較するときの不等号: ConditionKey
            // https://dbflute.seasar.org/ja/manual/function/ormapper/conditionbean/about.html
            // <=, >=, <, >,とかで書けない
            // (A)GreaterThan(B): A > B
            // (A)GreaterEqual(B): A >= B
            // (A)LessThan(B): A < B
            // (A)LessEqual(B): A <= B
            // 購入>=正式会員日時
            cb.columnQuery(formalizedMemberDatetimeCol).lessEqual(purchaseDatetime);
            //cb.columnQuery(purchaseDatetime).lessEqual(officialMemberDatetime.plusDays(7));
            // 0929修正メモ
            // Before: 7日後の同時刻まで (purchaseDatetime <= formalizedDatetime + 7日(時刻そのまま))
            // After : 7日後の23:59:59まで、8日後の00:00:00になったらアウト
            // (purchaseDatetime < formalizedDatetime + 8日を日付の始まり(00:00:00)に切り捨てた値)
            // truncTime()で時刻を00:00:00に切り捨てられるので、lessEqualではなくlessThan(未満)にして
            // 8日目の始まりより前ならOK=実質7日目の終わりまで含む、という条件にする
            cb.columnQuery(purchaseDatetime).lessThan(formalizedMemberDatetimeCol)
                    .convert(op -> op.addDay(8).truncTime());
            // plusDaysかと思ったけど、convertでaddDayを使うのdが正しいらしい
            // #1on1: 関数に ...Datetime って名前を付けちゃったもんだから、ついつい引きづられて plusDays() しようとしちゃったかな (2026/09/22)
            // done haru なので、officialMemberDatetime → officialMemberDatetimeCol とか by jflute (2026/09/22)
            // 0927修正メモ
            // formalizedMemberDatetimeColに変数名を変更した
            // 利尻昆布のお話。Wikipedia, Github。
            // #1on1: plusするにしてもここではない。Datetimeにplusするのは固定値イメージになっちゃう (2026/09/22)
        });

        // Assert
        assertFalse(purchaseList.isEmpty()); // 空チェック
        for (Purchase purchase : purchaseList) {
            // 上位の商品カテゴリ名が取得できていることをアサート
            assertNotNull(purchase.getProduct().get().getProductCategory().get().getProductCategorySelf().get()
                    .getProductCategoryName());
            // 購入日時が正式会員になってから一週間以内であることをアサート
            // 0929修正メモ: 上のクエリの解釈変更(7日目の終わりまで含む)に合わせてアサートも変更
            LocalDateTime formalizedMemberDatetime = purchase.getMember().get().getFormalizedDatetime();
            assertTrue(purchase.getPurchaseDatetime().compareTo(formalizedMemberDatetime) >= 0);
            LocalDateTime eighthDayBegin = formalizedMemberDatetime.toLocalDate().plusDays(8).atStartOfDay();
            assertTrue(purchase.getPurchaseDatetime().isBefore(eighthDayBegin));
        }
    }

    /*
     * Platinumストレッチ⑧
    1974年までに生まれた、もしくは不明の会員を検索
     - 画面からの検索条件で1974年がリクエストされたと想定
     - Arrange で String の "1974/01/01" を一度宣言してから日付クラスに変換
     - その日付クラスの値を、(日付移動などせず)そのまま使って検索条件を実現
     - 会員ステータス名称、リマインダ質問と回答、退会理由入力テキストを取得する(ログ出力) ※1
     - 若い順だが生年月日が null のデータを最初に並べる
     - 生年月日が指定された条件に合致することをアサート (1975年1月1日なら落ちるように)
     - Arrangeで "きわどいデータ" ※2 を作ってみましょう (Behavior の updateNonstrict() ※3 を使って)
     - 検索で含まれるはずの "きわどいデータ" が検索されてることをアサート (アサート自体の保証のため)
     - 生まれが不明の会員が先頭になっていることをアサート
    ※1: ログについて、値がない項目は "none" を出力。if文使わないように。ヒント: Java8なら map()
    ※2: 1974年12月31日生まれの人、1975年1月1日生まれの人。前者は検索に含まれて、後者は含まれない。テストデータに存在しない、もしくは、存在に依存するのがためらうほどのピンポイントのデータは、自分で作っちゃうというのも一つの手。
    (エクササイズ 6 や7 でやっていた adjust がまさしくそれ: 同じように adjustXxx()という感じでprivateメソッドにしましょう)
    ※3: 1 から 9 までの任意の会員IDを選び updateNonstrict()してみましょう。まあ、一桁代の会員IDが存在すること自体への依存は割り切りで。
    最低限それだけのテストデータで用意されていないとお話にならないってことで。
    ※今後、"きわどいデータ" を作ってアサートを確かなものにするかどうかは自分の判断で。
    */
    public void test_birthdateBefore19740101OrNull() throws Exception {
        // Arrange
        String targetBirthdateInput = "1974/01/01"; // 絞り込むための起点の日にちをここで用意する
        // スラッシュ区切りでの文字列をパースする際は、java.time.format.DateTimeFormatterを使うと良さそう
        // LocalDate.parse()は、デフォルトではyyyy-MM-dd形式の文字列しかパースできないらしい
        // memo: 日付について解説してもらった　https://ja.wikipedia.org/wiki/ISO_8601
        // done haru 細かいけど、単に targetBirthdate だけでもいいかなと。Birthdate に日付型であるニュアンスが含まれているので by jflute (2026/09/22)
        // 0929メモ
        // targetBirthdateLocalDateをtargetBirthdateに変更した場合、StringのtargetBirthdateと被ってしまう。
        // どっちかというと String targetBirthdate = "1974/01/01";の方が直感的にtargetBirthdate本体な気がするけど、パースした後のLocalDate版の方が本体になるのか？🧐
        // String targetBirthdate = "1974/01/01";は一旦、String targetBirthdateInput =
        // "1974/01/01";でおいてみる
        // targetBirthdate -> targetBirthdateInput
        // targetBirthdateLocaldate -> targetBirthdate
        LocalDate targetBirthdate = LocalDate.parse(targetBirthdateInput,
                DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        // 際どいテストデータの作成
        // 際どい　= 境界値テストみたいな話？s
        // 1974年12月31日生まれの人、1975年1月1日生まれの人を作る
        // 1006修正メモ: 会員ID:1が「際どいデータ(境界値)」であることをコード上でも表現するため、変数化した
        int borderMemberId = 1; // 境界値テスト用:1974/12/31生まれ(範囲内のギリギリ)
        adjustMemberBirthdate(borderMemberId, LocalDate.of(1974, 12, 31)); // 1974年12月31日生まれの人を作る
        adjustMemberBirthdate(9, LocalDate.of(1975, 1, 1)); // 1975年1月1日生まれの人を作る

        // Act
        // 複数指定になるため、List型で取得する
        ListResultBean<Member> memberList = memberBhv.selectList(cb -> {
            // 会員ステータス名称、リマインダ質問と回答、退会理由入力テキストを取得するためにセットする(select句たち)
            cb.setupSelect_MemberStatus();
            cb.setupSelect_MemberSecurityAsOne();
            cb.setupSelect_MemberWithdrawalAsOne();
            // done haru "where句たち" の中に、"order by句たち" が含まれてしまっている by jflute (2026/09/22)
            // 0929修正メモ: 見出しコメントの下に種類の違う句が紛れていたので、where句たちとorder by句たちを分離した
            // where句たち
            // 0929メモ
            // 一旦ここまで
            // done haru [いいね] DBFluteのFromToOptionの使い方完璧 by jflute (2026/09/22)
            // done haru [あどばいす] 一応、FromToOptionを使えば、orScopeQuery()を使わないで実現することもできる by jflute (2026/09/22)
            // 1006memo
            // FromToについて
            // https://dbflute.seasar.org/ja/manual/function/ormapper/conditionbean/query/fromto.html#date
            // > FromToOptionを使えば、orScopeQuery()を使わないで実現することもできる
            // これかー！　→ https://dbflute.seasar.org/ja/manual/function/ormapper/conditionbean/query/fromto.html#orisnull
            // 生年月日が1974年1月1日以前の会員、もしくは生年月日が不明の会員を検索するための条件を設定
            // cb.orScopeQuery(orCB -> {
            //     orCB.query().setBirthdate_FromTo(null, targetBirthdate, op -> op.compareAsYear()
            //             .allowOneSide());
            //     orCB.query().setBirthdate_IsNull();
            // });
            cb.query().setBirthdate_FromTo(null, targetBirthdate, op -> op.compareAsYear().allowOneSide().orIsNull());

            // order by句たち
            // 若い順だが生年月日が null のデータを最初に並べる
            cb.query().addOrderBy_Birthdate_Asc().withNullsFirst();
        });

        // Assert
        assertFalse(memberList.isEmpty()); // 空チェック

        // done haru UnitTestとはいえ、会員ID:1さんが1974/12/31の際どいデータであることを変数名とかで表現したいね by jflute (2026/09/22)
        // コメントで補足はしてくれているけど、member.getMemberId().equals(1) のコードだけ見るとなんのことやらとなってしまうので。
        // 1006修正メモ: 会員ID:1が「際どいデータ(境界値)」であることをコード上でも表現するため、変数化した(borderMemberId)
        // 検索で含まれるはずのきわどいデータ (1974/12/31生まれの会員ID1) が検索されてることをアサート
        boolean containsBorderMember = false;
        for (Member member : memberList) {
            if (member.getMemberId().equals(borderMemberId)) {
                containsBorderMember = true;
            }
        }
        assertTrue(containsBorderMember);

        // 生まれが不明の会員が先頭になっていることをアサート
        assertNull(memberList.get(0).getBirthdate());

        for (Member member : memberList) {
            // 会員ステータス名称、リマインダ質問と回答、退会理由入力テキストをログに出力
            String memberStatusName = member.getMemberStatus().map(status -> status.getMemberStatusName())
                    .orElse("none");
            String reminderQuestion = member.getMemberSecurityAsOne().map(security -> security.getReminderQuestion())
                    .orElse("none");
            String reminderAnswer = member.getMemberSecurityAsOne().map(security -> security.getReminderAnswer())
                    .orElse("none");
            String withdrawalReasonInputText = member.getMemberWithdrawalAsOne()
                    .map(withdrawal -> withdrawal.getWithdrawalReasonInputText()).orElse("none");
            log(memberStatusName, reminderQuestion, reminderAnswer, withdrawalReasonInputText);

            LocalDate memberBirthdate = member.getBirthdate();

            // done haru この行こそすっきり見やすくしたいところなので、member.getBirthdate()を変数にして欲しい by jflute (2026/09/22)
            // 1006修正メモ: memberBirthdateとして変数化して抽出
            // 生年月日が1974年1月1日以前の会員、もしくは生年月日が不明の会員であることをアサート
            assertTrue(memberBirthdate == null || memberBirthdate.getYear() <= targetBirthdate.getYear());
        }
    }

    private void adjustMemberBirthdate(int memberId, LocalDate birthdate) {
        Member member = new Member();
        member.setMemberId(memberId);
        member.setBirthdate(birthdate);
        memberBhv.updateNonstrict(member);
        // 0912memo
        // updateNonstric()について
        // 更新したいカラムだけをセットして、主キーを指定してupdateすることができる
    }
    // done jflute ここまでレビューした。続きはまた今度 (2026/09/22)

    /*
     * Platinumストレッチ⑨
     * 2005年6月に正式会員になった会員を先に並べて生年月日のない会員を検索
     * - 画面からの検索条件で2005年6月がリクエストされたと想定
     * - Arrange で String の "2005/06/01" を一度宣言してから日付クラスに変換
     * - その日付クラスの値を、(日付移動などせず)そのまま使って検索条件を実現
     * - 第二ソートキーは会員IDの降順
     * - 検索された会員の生年月日が存在しないことをアサート
     * - 2005年6月に正式会員になった会員が先に並んでいることをアサート (先頭だけじゃなく全体をチェック)
     */
    // 考え方→2005年6月に正式会員になる=2005/06/01から2006/06/30までの間に正式会員になった会員を検索する
    public void test_formalizedMemberDatetimeIn200506AndBirthdateIsNull() throws Exception {
        // Arrange
        // done haru 文字列の方は、...Dateじゃなくて...DateExpとかにして... by jflute (2026/10/27)
        // メインで使う targetFormalizedLocalDate を targetFormalizedDate にしよう。
        // 理由:
        // o 文字列の日付表現というのを表現したいところ (特にStringとLocalDateが入り混じるなら)
        // o メインで使う変数の方を優遇して良い名前を使おう
        // 1117修正メモ
        // メインで使用する変数名をシンプルな名前にrenameしたtargetFormalizedDate
        String targetFormalizedDateExp = "2005/06/01"; // 絞り込むための起点の日にちをここで用意する
        LocalDate targetFormalizedDate = LocalDate.parse(targetFormalizedDateExp,
                DateTimeFormatter.ofPattern("yyyy/MM/dd"));

        // Act
        // 複数指定になるため、List型で取得する
        ListResultBean<Member> memberList = memberBhv.selectList(cb -> {
            // where句たち
            // 生年月日のない会員を検索するための条件を設定
            cb.query().setBirthdate_IsNull();
            // order by句たち
            // 2005年6月に正式会員になった会員を先に並べる
            // (targetFormalizedDateをfrom/to両方に渡し、compareAsMonthでその月の範囲に変換してもらう)
            // TODO jflute どっか1on1でManualOrderのよもやま話をする (2026/10/27)
            cb.query().addOrderBy_FormalizedDatetime_Asc().withManualOrder(orderOp -> {
                // done haru op と opt はさすがに紛らわしいので、ここまで混じったら... by jflute (2026/10/27)
                //  e.g. op と fromToOp or orderOp と fromToOp
                // というように業務的な意味を付けてぱっと見で区別できる方が直感的。
                // op はその短いスコープで一つしかないからこそ採用できる名前。
                // 1117修正メモ
                // 今までの書き方踏襲でopにしていたが、どっちが何のオプションか名前から読み取れないので紛らわしいため
                // orderOpとfromToOpにrenameした
                orderOp.when_FromTo(targetFormalizedDate, targetFormalizedDate, fromToOp -> fromToOp.compareAsMonth());
            });
            // 第二ソートキーは会員IDのd降順
            cb.query().addOrderBy_MemberId_Desc();
        });

        // Assert
        assertFalse(memberList.isEmpty()); // 空チェック

        // 検索された会員の生年月日が存在しないことをアサート
        for (Member member : memberList) {
            assertNull(member.getBirthdate());
        }

        // 2005年6月に正式会員になった会員が先に並んでいることをアサート (先頭だけじゃなく全体をチェック)
        boolean sawOutOfTargetMonth = false; // 一度「対象月ではない会員」が出てきたら、それ以降に「対象月の会員」が現れないことを確認する
        boolean sawInTargetMonth = false; // 対象月の会員を、1人でも見たかどうかを記録しておく変数
        for (Member member : memberList) {
            // done haru [いいね] formalizedDatetimeが変数に出されてて判定ロジック読みやすい by jflute (2026/10/27)
            LocalDateTime formalizedDatetime = member.getFormalizedDatetime();
            boolean inTargetMonth = formalizedDatetime != null
                    && formalizedDatetime.getYear() == targetFormalizedDate.getYear()
                    && formalizedDatetime.getMonthValue() == targetFormalizedDate.getMonthValue();
            if (inTargetMonth) {
                sawInTargetMonth = true;
                // done haru 仮にテストデータに一つも対象月の会員が存在しなかったら、素通りgreenになってしまう。 by jflute (2026/10/27)
                // テストが成立していることを確認するために、この分岐が通ることを保証しましょう。
                // 1117修正メモ
                // 対象月の会員を見たかを覚えておくsawInTargetMonthを追加し、ループ後にassertTrueで確認するようにした。
                // sawOutOfTargetMonthは並び順のチェック用でsawInTargetMonthはそのチェックが空振りしてないかの確認をする
                // 変数名ややこしい🤔？
                assertFalse(sawOutOfTargetMonth); // 対象月じゃない会員より後に対象月の会員が来たらNG
            } else {
                sawOutOfTargetMonth = true;
            }
        }
        assertTrue(sawInTargetMonth); // 対象月の会員が少なくとも1人は存在することを確認
    }

    /*
     * [ページング検索の練習]
     * 全ての会員をページング検索
     * 会員ステータス名称も取得
     * 会員IDの昇順で並べる
     * ページサイズは 3、ページ番号は 1 で検索すること
     * 会員ID、会員名称、会員ステータス名称をログに出力
     * SQLのログでカウント検索時と実データ検索時の違いを確認
     * 総レコード件数が会員テーブルの全件であることをアサート
     * 総ページ数が期待通りのページ数(計算で導出)であることをアサート
     * 検索結果のページサイズ、ページ番号が指定されたものであることをアサート
     * 検索結果が指定されたページサイズ分のデータだけであることをアサート
     * PageRangeを 3 にして PageNumberList を取得し、[1, 2, 3, 4]であることをアサート
     * 前のページが存在しないことをアサート
     * 次のページが存在することをアサート
     */
    public void test_paging_basic() throws Exception {
        // Arrange
        // ページサイズ、ページ番号
        int pageSize = 3;
        int pageNumber = 1;
        // 総レコード件数が会員テーブルの全件であることをアサートしたいので事前に会員テーブルの全件数を取っておく（比較用）
        int allMemberCount = memberBhv.selectCount(cb -> {
        });

        // Act
        PagingResultBean<Member> page = memberBhv.selectPage(cb -> {
            cb.setupSelect_MemberStatus();
            cb.query().addOrderBy_MemberId_Asc();
            cb.paging(pageSize, pageNumber);
        });

        // Assert
        for (Member member : page) {
            Integer memberId = member.getMemberId();
            String memberName = member.getMemberName();
            String memberStatusName = member.getMemberStatus().get().getMemberStatusName();
            log(memberId, memberName, memberStatusName);
        }

        // 総レコード件数
        assertEquals(allMemberCount, page.getAllRecordCount());

        // 総ページ数 (全件数をページサイズで割って、余りがあれば +1)
        int expectedAllPageCount = allMemberCount / pageSize + (allMemberCount % pageSize > 0 ? 1 : 0);
        assertEquals(expectedAllPageCount, page.getAllPageCount());

        // ページサイズ、ページ番号
        assertEquals(pageSize, page.getPageSize());
        assertEquals(pageNumber, page.getCurrentPageNumber());

        // ページサイズ分のデータだけ
        assertEquals(pageSize, page.size());

        // PageRange
        List<Integer> pageNumberList = page.pageRange(op -> op.rangeSize(3)).createPageNumberList();
        assertEquals(Arrays.asList(1, 2, 3, 4), pageNumberList);

        // 前後のページ
        assertFalse(page.existsPreviousPage());
        assertTrue(page.existsNextPage());
    }

    /*
     * [カーソル検索の練習]
     * 会員ステータスの表示順カラムで会員を並べてカーソル検索
     * - 会員ステータスの "表示順" カラムの昇順で並べる
     * - 会員ステータスのデータも取得
     * - その次には、会員の会員IDの降順で並べる
     * - 会員ステータスが取れていることをアサート
     * - 会員が会員ステータスごとに固まって並んでいることをアサート
     * - 検索したデータをまるごとメモリ上に持ってはいけない
     * (要は、検索結果レコード件数と同サイズのリストや配列の作成はダメ)
     */
    public void test_cursor_basic() throws Exception {
        // Arrange
        String[] previousStatusCodeArray = { null }; // 直前の会員のステータスコードを記録する配列　nullで初期化
        Set<String> appearedStatusCodeSet = new HashSet<>(); // これまでに出てきた会員ステータスコードを記録する
        int[] count = { 0 }; // 処理した会員の数をカウントする

        // Act
        memberBhv.selectCursor(cb -> {
            cb.setupSelect_MemberStatus();
            cb.query().queryMemberStatus().addOrderBy_DisplayOrder_Asc();
            cb.query().addOrderBy_MemberId_Desc();
        }, member -> {
            // Assert (カーソル検索なので1件ずつその場で検証する)
            assertTrue(member.getMemberStatus().isPresent());
            MemberStatus status = member.getMemberStatus().get();
            String currentStatusCode = status.getMemberStatusCode();
            log(member.getMemberId(), currentStatusCode);

            // 一度切り替わったステータスが再び出てきたら、固まって並んでいない
            // (currentはnullにならないので左に置く。1件目はpreviousがnullで切り替わり扱いになるが、Setが空なので問題ない)
            String previousStatusCode = previousStatusCodeArray[0];
            if (!currentStatusCode.equals(previousStatusCode)) {
            	// #1on1: ここに来たことが保証されないとテスト成立しない (2026/12/01)
            	// but 最初の null to A のときに来てもそれは業務チェックにならないので、
            	// A to B のときの入りを検知して保証しないといけない。
            	// ただまあ appearedStatusCodeSet が2件あればそうなるでしょうということでそれでO。
                assertFalse(appearedStatusCodeSet.contains(currentStatusCode));
            }
            previousStatusCodeArray[0] = currentStatusCode;
            appearedStatusCodeSet.add(currentStatusCode);
            count[0]++;
        });
        // #1on1: ということで、ここで2種類以上来たことを保証するとより良い (2026/12/01)
        assertTrue(appearedStatusCodeSet.size() >= 2);

        // #1on1: いいね、空振り防止を応用してる (2026/12/01)
        assertTrue(count[0] > 0); // 1件も検索されずにテストが通ってしまうのを防ぐ（空振り防止）

        // #1on1: $こういう細かい配慮、気づくコツは？ (2026/12/01)
        // 気づくコツというか、気付けるようになるコツ。
        //
        // A. 自分の失敗、配慮が抜けて変なことになっちゃった経験をたくさん持つ
        //  i 体験と経験の違い、体験を経験にできるか？
        //  i 体験したときの意識(振り返り)
        //  i 経験をたくさん持つの "持つ" 効率が全然変わる
        //  i ↑小さな失敗から学んで大きな失敗を未然に防げたら良い (そのためのコツ↑)
        //
        // B. 他人の失敗も自分の経験に
        //  i 他人のバグ修正も、なんでこんなミスしたんだろう？って少し踏み込む
        //  i 他人(先輩)の失敗談をひたすら聞く
        //
        // C. 常に疑ってるくらいでちょうどいい (プログラミングにおいては)
        //  i なんかバグがある、ミスがある、抜けがある、前提で見る
        //  i 自分絶対間違えているだろうって精神状態
    }
}
