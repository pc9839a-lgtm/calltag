package kr.pagero.calltag;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 더보기의 진입점을 목적별로 분리해서 충분한 간격으로 노출한다. */
public final class MoreSettingsHubView extends LinearLayout {
    private final List<MenuItem> items = new ArrayList<>();
    private final List<Section> sections = new ArrayList<>();

    public MoreSettingsHubView(Context context) {
        this(context, null);
    }

    public MoreSettingsHubView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public MoreSettingsHubView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(VERTICAL);

        EditText search = new EditText(getContext());
        search.setSingleLine(true);
        search.setHint("설정 검색");
        search.setTextSize(14f);
        search.setTextColor(getContext().getColor(R.color.text_primary));
        search.setHintTextColor(getContext().getColor(R.color.text_muted));
        search.setBackgroundResource(R.drawable.bg_input);
        search.setPadding(dp(14), 0, dp(14), 0);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                filter(s == null ? "" : s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        addView(search, new LayoutParams(LayoutParams.MATCH_PARENT, dp(48)));

        Section work = section("고객과 문자");
        work.addMenu("통화 후 자동화", "수신 발신 부재중 자동 문자 SMS 발송 캘린더 설정",
                v -> start(MessageAutomationSettingsActivity.class));
        work.addMenu("문자 관리", "통화 후 자동문자 템플릿 그룹 단체문자 발송 관리",
                v -> start(SettingsGroupActivity.intent(getContext(), SettingsGroupActivity.GROUP_MESSAGE)));
        work.addMenu("고객 관리", "고객 상태 일정 종류 통화 후 팝업 제외",
                v -> start(SettingsGroupActivity.intent(getContext(), SettingsGroupActivity.GROUP_CUSTOMER)));

        Section phone = section("전화 설정");
        LayoutInflater.from(getContext()).inflate(R.layout.row_phone_settings, phone.rows, true);
        phone.register(phone.rows.findViewById(R.id.enableMonitorButton), "통화 감지 권한 기록");
        View caller = phone.rows.findViewById(R.id.callerIdRow);
        caller.setOnClickListener(v -> caller.findViewById(R.id.callerIdSetupButton).performClick());
        phone.register(caller, "발신자 정보 수신 전화 고객정보 권한");

        Section account = section("내 정보");
        account.addMenu("계정", "내 정보 로그인 로그아웃 회원탈퇴",
                v -> start(AccountActivity.class));
        account.addMenu("이용권", "구독 결제 무료 이용권 요금제 구매 복원",
                v -> start(BillingEntitlementActivity.class));

        Section service = section("연동과 추천");
        service.addMenu("외부 문의 연동", "외부 문의 자동수신 메타 리드 광고 구글 폼 웹훅 연동",
                v -> start(ExternalLeadIntegrationActivity.class));
        service.addMenu("Webhook 필드 매핑", "외부폼 웹훅 샘플 전화번호 이름 이메일 문의내용 필드 연결",
                v -> start(WebhookMappingActivity.class));
        service.addMenu("Direct API", "외부 DB 서버 API Key 키 문의 직접 연동 자동수신",
                v -> start(DirectApiIntegrationActivity.class));
        service.addMenu("페이지로", "페이지로 연결 연동 문의 고객 자동등록",
                v -> start(PageroConnectionCompactActivity.class));
        service.addMenu("친구 추천 수익", "추천인 추천코드 친구 초대 무료체험 5일 유료 결제 20% 추천 수익 정산",
                v -> start(ReferralPartnerActivity.class));

        Section app = section("앱 관리");
        app.addValueMenu("테마", CallTagThemeManager.currentLabel(getContext()),
                "화면 블랙 화이트 다크 라이트 색상",
                v -> CallTagThemeManager.showChooser(getContext()));
        app.addMenu("데이터 관리", "동기화 데이터 보호 복구 백업 복원 기기 변경",
                v -> start(SettingsGroupActivity.intent(getContext(), SettingsGroupActivity.GROUP_DATA)));
        app.addMenu("앱 정보", "버전 서비스 이용약관 개인정보처리방침 고객센터 문의",
                v -> start(AppInfoActivity.class));
    }

    private Section section(String title) {
        Section section = new Section(title);
        sections.add(section);
        addView(section.root, topMargin(sections.size() == 1 ? 18 : 20));
        return section;
    }

    private void filter(String raw) {
        String query = raw.trim().toLowerCase(Locale.KOREA);
        for (MenuItem item : items) {
            boolean visible = query.isEmpty() || item.searchText.contains(query);
            item.row.setVisibility(visible ? VISIBLE : GONE);
        }
        for (Section section : sections) section.refreshVisibility();
    }

    private void start(Class<?> destination) {
        ExternalLeadSyncWorkScheduler.reconcile(getContext());
        getContext().startActivity(new Intent(getContext(), destination));
    }

    private void start(Intent intent) {
        ExternalLeadSyncWorkScheduler.reconcile(getContext());
        getContext().startActivity(intent);
    }

    private final class Section {
        final LinearLayout root;
        final LinearLayout rows;
        final List<MenuItem> menuItems = new ArrayList<>();

        Section(String title) {
            root = new LinearLayout(getContext());
            root.setOrientation(VERTICAL);

            TextView label = new TextView(getContext());
            label.setText(title);
            label.setTextColor(getContext().getColor(R.color.text_secondary));
            label.setTextSize(13f);
            label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            label.setIncludeFontPadding(false);
            label.setPadding(dp(4), 0, 0, 0);
            root.addView(label, new LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

            rows = new LinearLayout(getContext());
            rows.setOrientation(VERTICAL);
            rows.setBackgroundResource(R.drawable.bg_card);
            rows.setClipToOutline(true);
            root.addView(rows, topMargin(8));
        }

        void addMenu(String title, String keywords, View.OnClickListener listener) {
            addValueMenu(title, null, keywords, listener);
        }

        void addValueMenu(String title, String value, String keywords, View.OnClickListener listener) {
            LinearLayout row = new LinearLayout(getContext());
            row.setOrientation(HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), 0, dp(8), 0);
            row.setMinimumHeight(dp(50));
            TypedValue background = new TypedValue();
            if (getContext().getTheme().resolveAttribute(android.R.attr.selectableItemBackground,
                    background, true)) row.setBackgroundResource(background.resourceId);
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(listener);

            TextView titleView = new TextView(getContext());
            titleView.setText(title);
            titleView.setTextSize(15f);
            titleView.setTextColor(getContext().getColor(R.color.text_primary));
            titleView.setIncludeFontPadding(false);
            row.addView(titleView, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

            if (value != null && !value.trim().isEmpty()) {
                TextView valueView = new TextView(getContext());
                valueView.setText(value.trim());
                valueView.setTextSize(14f);
                valueView.setTextColor(getContext().getColor(R.color.primary));
                valueView.setIncludeFontPadding(false);
                valueView.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
                LinearLayout.LayoutParams valueParams = new LayoutParams(
                        LayoutParams.WRAP_CONTENT, dp(52));
                valueParams.rightMargin = dp(6);
                row.addView(valueView, valueParams);
            }

            TextView arrow = new TextView(getContext());
            arrow.setText("›");
            arrow.setTextSize(24f);
            arrow.setTextColor(getContext().getColor(R.color.text_muted));
            arrow.setGravity(Gravity.CENTER);
            row.addView(arrow, new LayoutParams(dp(30), dp(52)));

            register(row, title + " " + (value == null ? "" : value) + " " + keywords);
            rows.addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        }

        void register(View row, String searchText) {
            MenuItem item = new MenuItem(row, searchText.toLowerCase(Locale.KOREA));
            items.add(item);
            menuItems.add(item);
        }

        void refreshVisibility() {
            boolean any = false;
            for (MenuItem item : menuItems) {
                if (item.row.getVisibility() == VISIBLE) {
                    any = true;
                    break;
                }
            }
            root.setVisibility(any ? VISIBLE : GONE);
        }
    }

    private static final class MenuItem {
        final View row;
        final String searchText;

        MenuItem(View row, String searchText) {
            this.row = row;
            this.searchText = searchText;
        }
    }

    private LayoutParams topMargin(int value) {
        LayoutParams params = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(value);
        return params;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
