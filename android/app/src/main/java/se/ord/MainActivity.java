package se.ord;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import static android.view.ViewGroup.LayoutParams.*;

public class MainActivity extends Activity {
    static final int PAPER = 0xfff0ebe0, INK = 0xff302b25, SOFT = 0xff695e51, GRAY = 0xff696969;
    final Handler timer = new Handler(Looper.getMainLooper());
    State state;
    int position;
    Deck.Card shown;
    ImageButton heart;
    TextView cross, titleView;
    WordTape page;
    Dialog panel;

    int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    LinearLayout column() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        return box;
    }

    TextView text(String value, int size, int color, int style) {
        TextView label = new TextView(this);
        label.setText(value);
        label.setTypeface(Faces.get(this, state.family, style));
        label.setTextSize(size);
        label.setTextColor(color);
        label.setLineSpacing(0, 1.08f);
        label.setGravity(Gravity.CENTER);
        return label;
    }

    ImageButton icon(int image, String label, Runnable action) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(image);
        b.setContentDescription(label);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x203c3020), null, null));
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(56), dp(56)));
        b.setOnClickListener(v -> action.run());
        return b;
    }

    void line(LinearLayout box, String value, int size, int color, int style, int gap) {
        TextView t = text(value, size, color, style);
        t.setPadding(0, dp(gap), 0, 0);
        box.addView(t, MATCH_PARENT, WRAP_CONTENT);
    }

    LinearLayout content(Deck.Card card) {
        if (card == null) {
            LinearLayout empty = column();
            empty.setGravity(Gravity.CENTER);
            line(empty,"No words remaining",21,SOFT,Typeface.ITALIC,0);
            return empty;
        }
        Deck.Word w = card.word;
        LinearLayout box = column();
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(30), dp(24), dp(30), dp(24));
        int maxSize = w.name.length() > 8 ? 35 : 41;
        TextView heading = text(w.name, maxSize, INK, Typeface.BOLD);
        heading.setMaxLines(w.name.contains(" ") ? 2 : 1);
        heading.setAutoSizeTextTypeUniformWithConfiguration(12, maxSize, 1,
                android.util.TypedValue.COMPLEX_UNIT_SP);
        box.addView(heading, MATCH_PARENT, WRAP_CONTENT);
        line(box, w.displayType() + (w.forms.isEmpty() ? "" : "   " + w.forms), 15, GRAY, Typeface.ITALIC, 5);
        for (int i = 0; i < w.meanings.length; i++) {
            int j = (card.sense + i) % w.meanings.length;
            line(box, w.meanings[j], 22, INK, Typeface.NORMAL, 21);
            line(box, w.examples[j], 15, SOFT, Typeface.ITALIC, 7);
        }
        return box;
    }

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        Window win = getWindow();
        win.setStatusBarColor(PAPER);
        win.setNavigationBarColor(PAPER);
        win.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        LinearLayout root = column();
        root.setBackgroundColor(PAPER);
        page = new WordTape(this, this::move);
        root.addView(page, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER);
        bar.setPadding(0, 0, 0, dp(20));
        bar.addView(icon(R.drawable.list, "Liked words", this::likes));
        heart = icon(R.drawable.heart, "Like", this::toggle);
        LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) heart.getLayoutParams();
        p.setMargins(dp(15), 0, dp(15), 0);
        bar.addView(heart);
        cross = new TextView(this);
        cross.setTextSize(31);
        cross.setTextColor(INK);
        cross.setGravity(Gravity.CENTER);
        cross.setTypeface(Typeface.DEFAULT);
        cross.setIncludeFontPadding(false);
        cross.setBackground(new RippleDrawable(ColorStateList.valueOf(0x203c3020),null,null));
        cross.setOnClickListener(v -> {
            if (shown == null) return;
            Set<String> ids = state.set("learned");
            if (!ids.add(shown.word.id)) ids.remove(shown.word.id);
            state.update("learned",ids);
            refresh();
        });
        LinearLayout.LayoutParams crossSize = new LinearLayout.LayoutParams(dp(56),dp(56));
        crossSize.rightMargin = dp(15);
        bar.addView(cross,crossSize);
        bar.addView(icon(R.drawable.settings, "Settings", this::settings));
        root.addView(bar, MATCH_PARENT, WRAP_CONTENT);
        setContentView(root);
        if (saved == null) openWidget(getIntent());
    }

    void openWidget(Intent intent) {
        String key = intent.getStringExtra("card");
        if (key == null) return;
        if (panel != null) panel.dismiss();
        State s = new State(this);
        if (s.active() != null && key.equals(s.active().key())) {
            s.prefs.edit().remove("preview").apply();
        } else if (State.find(s.cards,key) >= 0) s.open(key);
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        openWidget(intent);
        refresh();
    }
    @Override protected void onResume() { super.onResume(); refresh(); }
    @Override protected void onPause() { timer.removeCallbacksAndMessages(null); super.onPause(); }

    void refresh() { render(0); }
    void render(int direction) {
        state = new State(this);
        position = state.current();
        shown = state.at(position, 0);
        page.bind(content(state.at(position,-1)), content(shown), content(state.at(position,1)), direction);
        updateHeart();
        WordWidget.sync(this);
        timer.removeCallbacksAndMessages(null);
        timer.postDelayed(this::refresh, Math.max(100, state.next() - System.currentTimeMillis() + 30));
    }

    void move(int delta) {
        state.choose(position + delta);
        render(delta);
        if (shown != null) page.announceForAccessibility(shown.word.name);
    }
    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_PAGE_DOWN || code == KeyEvent.KEYCODE_PAGE_UP) {
            move(code == KeyEvent.KEYCODE_PAGE_DOWN ? 1 : -1);
            return true;
        }
        return super.onKeyDown(code, e);
    }

    void updateHeart() {
        heart.setVisibility(shown == null ? View.INVISIBLE : View.VISIBLE);
        cross.setVisibility(heart.getVisibility());
        if (shown == null) return;
        boolean learned = state.learned.contains(shown.word.id);
        cross.setText(learned ? "↶" : "×");
        cross.setContentDescription(learned ? "Restore word" : "Mark as learned");
        boolean liked = state.set("likes").contains(shown.word.id);
        heart.setImageResource(liked ? R.drawable.liked : R.drawable.heart);
        heart.setContentDescription(liked ? "Unlike" : "Like");
    }
    void toggle() {
        Set<String> names = state.set("likes");
        if (!names.add(shown.word.id)) names.remove(shown.word.id);
        state.saveLikes(names);
        refresh();
    }

    LinearLayout sheet(String title) {
        panel = new Dialog(this, android.R.style.Theme_Material_Light_NoActionBar);
        LinearLayout base = column();
        base.setBackgroundColor(PAPER);
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(8), dp(10), dp(16), dp(6));
        header.addView(icon(R.drawable.back, "Back", panel::dismiss));
        titleView = text(title, 26, INK, Typeface.NORMAL);
        header.addView(titleView);
        base.addView(header);
        ScrollView scroll = new ScrollView(this);
        LinearLayout body = column();
        body.setPadding(dp(30), 0, dp(30), dp(32));
        scroll.addView(body);
        base.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        panel.setContentView(base);
        panel.getWindow().setStatusBarColor(PAPER);
        panel.getWindow().setNavigationBarColor(PAPER);
        panel.getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        panel.show();
        return body;
    }

    void likes() {
        LinearLayout body = sheet("Liked words");
        LinearLayout base = (LinearLayout) body.getParent().getParent();
        base.removeViewAt(1);
        ListView list = new ListView(this);
        list.setPadding(dp(30),0,dp(30),dp(32));
        list.setDivider(new ColorDrawable(0x303c3020));
        list.setDividerHeight(1);
        list.setSelector(new ColorDrawable(Color.TRANSPARENT));
        base.addView(list,new LinearLayout.LayoutParams(MATCH_PARENT,0,1));
        TextView empty = text("",17,SOFT,Typeface.ITALIC);
        empty.setPadding(0,dp(64),0,0);
        base.addView(empty,MATCH_PARENT,WRAP_CONTENT);
        list.setEmptyView(empty);
        showList(list,empty,false);
    }

    void showList(ListView list, TextView empty, boolean learned) {
        String field = learned ? "learned" : "likes";
        String label = learned ? "Learned words" : "Liked words";
        titleView.setText(label);
        titleView.setCompoundDrawablePadding(dp(10));
        titleView.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.chevron, 0);
        titleView.setContentDescription(label + ", switch lists");
        titleView.setMinHeight(dp(48));
        titleView.setOnClickListener(anchor -> {
            LinearLayout menu = column();
            menu.setBackgroundColor(PAPER);
            PopupWindow popup = new PopupWindow(menu,dp(204),WRAP_CONTENT,true);
            popup.setBackgroundDrawable(new ColorDrawable(PAPER));
            popup.setElevation(dp(5));
            popup.setOutsideTouchable(true);
            for (String name : new String[]{"Liked words","Learned words"}) {
                TextView row = text(name,18,INK,name.equals(label) ? Typeface.BOLD : Typeface.NORMAL);
                row.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
                row.setPadding(dp(18),0,0,0);
                row.setOnClickListener(v -> {
                    popup.dismiss();
                    showList(list,empty,name.equals("Learned words"));
                });
                menu.addView(row,MATCH_PARENT,dp(54));
            }
            popup.showAsDropDown(anchor);
        });
        empty.setText(learned ? "No learned words yet." : "No liked words yet.");
        Set<String> names = state.set(field);
        List<Deck.Word> entries = new ArrayList<>();
        for (Deck.Word w : state.deck.words) if (names.contains(w.id)) entries.add(w);
        java.text.Collator order = java.text.Collator.getInstance(new Locale("sv"));
        entries.sort((a,b) -> order.compare(a.name,b.name));
        list.setAdapter(new BaseAdapter() {
          public int getCount() { return entries.size(); }
          public Deck.Word getItem(int index) { return entries.get(index); }
          public long getItemId(int index) { return Long.parseLong(getItem(index).id); }
          public View getView(int index, View recycled, ViewGroup parent) {
            Deck.Word w = getItem(index);
            LinearLayout item = new LinearLayout(MainActivity.this);
            item.setGravity(Gravity.START | Gravity.TOP);
            item.setPadding(0,dp(13),0,dp(13));
            item.setMinimumHeight(dp(48));
            TextView word = text(w.name, 18, INK, Typeface.BOLD);
            TextView gloss = text(String.join(" / ",w.meanings), 15, SOFT, Typeface.NORMAL);
            word.setGravity(Gravity.START | Gravity.TOP);
            gloss.setGravity(Gravity.START | Gravity.TOP);
            word.setMaxWidth((getResources().getDisplayMetrics().widthPixels - dp(60)) / 2);
            gloss.setPadding(dp(12),0,0,0);
            item.addView(word, WRAP_CONTENT, WRAP_CONTENT);
            item.addView(gloss, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
            item.setOnClickListener(v -> {
                state.open(w.id + "/0");
                panel.dismiss();
                refresh();
            });
            item.setOnTouchListener(new View.OnTouchListener() {
                float x, y;
                boolean swipe;
                @Override public boolean onTouch(View v, MotionEvent e) {
                    float dx = e.getRawX()-x, dy = e.getRawY()-y;
                    switch (e.getActionMasked()) {
                        case MotionEvent.ACTION_DOWN:
                            x = e.getRawX();
                            y = e.getRawY();
                            swipe = false;
                            return true;
                        case MotionEvent.ACTION_MOVE:
                            if (!swipe && Math.abs(dx)>Math.max(dp(7),Math.abs(dy)*1.25f)) {
                                swipe = true;
                                v.getParent().requestDisallowInterceptTouchEvent(true);
                            }
                            if (swipe) v.setTranslationX(dx);
                            return true;
                        case MotionEvent.ACTION_UP:
                            if (swipe && Math.abs(dx)>v.getWidth()*.30f) {
                                Set<String> saved = state.set(field);
                                saved.remove(w.id);
                                state.update(field,saved);
                                refresh();
                                v.setEnabled(false);
                                v.animate().translationX(Math.signum(dx)*v.getWidth()).setDuration(160)
                                        .withEndAction(() -> {
                                            entries.remove(w);
                                            notifyDataSetChanged();
                                        }).start();
                                return true;
                            }
                            if (!swipe && Math.hypot(dx,dy)<dp(12)) v.performClick();
                            break;
                        case MotionEvent.ACTION_CANCEL: break;
                        default: return true;
                    }
                    v.animate().translationX(0).setDuration(150).start();
                    return true;
                }
            });
            return item;
          }
        });
    }

    void section(LinearLayout parent, String name) {
        TextView label = text(name, 20, INK, Typeface.BOLD);
        label.setGravity(Gravity.START);
        label.setPadding(0, dp(22), 0, dp(6));
        parent.addView(label);
    }

    void choices(LinearLayout body, Collection<String> items, Set<String> chosen, int count, Runnable check) {
        LinearLayout row = null;
        int i = 0;
        for (String name : items) {
            if (i++ % count == 0) { row = new LinearLayout(this); body.addView(row); }
            CheckBox b = new CheckBox(this);
            b.setText(name);
            b.setTextColor(INK);
            b.setTextSize(16);
            b.setTypeface(Faces.get(this,state.family,Typeface.NORMAL));
            b.setMinHeight(dp(46));
            b.setButtonTintList(ColorStateList.valueOf(SOFT));
            b.setChecked(chosen.contains(name));
            b.setOnClickListener(v -> {
                if (b.isChecked()) chosen.add(name); else chosen.remove(name);
                check.run();
            });
            row.addView(b,new LinearLayout.LayoutParams(0,WRAP_CONTENT,1));
        }
    }

    RadioGroup options(LinearLayout body,String[] labels,int selected,boolean sample) {
        RadioGroup group = new RadioGroup(this);
        for (int i = 0; i < labels.length; i++) {
            RadioButton b = new RadioButton(this);
            b.setId(View.generateViewId());
            b.setText(labels[i]);
            b.setTextColor(INK);
            b.setTextSize(sample ? 19 : 16);
            b.setTypeface(Faces.get(this,sample ? labels[i] : state.family,Typeface.NORMAL));
            b.setMinHeight(dp(46));
            b.setButtonTintList(ColorStateList.valueOf(SOFT));
            group.addView(b);
            if (i == selected) group.check(b.getId());
        }
        body.addView(group);
        return group;
    }
    int selection(RadioGroup group) {
        return group.indexOfChild(group.findViewById(group.getCheckedRadioButtonId()));
    }
    void settings() {
        LinearLayout body = sheet("Settings");
        Set<String> levels = new HashSet<>(state.levels), topics = new HashSet<>(state.topics);
        TextView done = text("Apply", 19, PAPER, Typeface.NORMAL);
        done.setBackgroundColor(INK);
        done.setMinHeight(dp(52));
        Runnable check = () -> {
            boolean valid = !state.deck.available(state.seed,state.round,levels,topics,state.likes,state.learned).isEmpty();
            done.setEnabled(valid);
            done.setText(valid ? "Apply" : "No matching words");
            done.setAlpha(valid ? 1 : .6f);
        };
        check.run();
        section(body, "Level");
        choices(body, Deck.BANDS, levels, 1, check);
        section(body, "Topic");
        choices(body, state.deck.categories(), topics, 2, check);
        section(body, "Typeface");
        RadioGroup fonts = options(body,Faces.NAMES,Arrays.asList(Faces.NAMES).indexOf(state.family),true);
        section(body, "Widget font size");
        RadioGroup sizes = options(body, new String[]{"Large", "Medium", "Small"},
                state.widgetSize.ordinal(), false);
        section(body, "Refresh");
        List<Integer> periods = Arrays.asList(1,6,12,24);
        RadioGroup group = options(body,new String[]{"Every hour","Every 6 hours","Twice a day","Every day"},
                periods.indexOf(state.hours),false);
        done.setOnClickListener(v -> {
            state.configure(levels, topics, periods.get(selection(group)), Faces.NAMES[selection(fonts)],
                    State.WidgetSize.values()[selection(sizes)]);
            panel.dismiss();
            refresh();
        });
        ((LinearLayout) body.getParent().getParent()).addView(done, MATCH_PARENT, WRAP_CONTENT);
    }
}


