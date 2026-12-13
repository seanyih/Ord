package se.ord;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.os.Bundle;
import android.text.*;
import android.widget.RemoteViews;

public class WordWidget extends AppWidgetProvider {
    private static final String REFRESH = "se.ord.REFRESH";
    private static PendingIntent alarm(Context c) {
        return PendingIntent.getBroadcast(c, 0, new Intent(c, WordWidget.class).setAction(REFRESH),
                PendingIntent.FLAG_IMMUTABLE);
    }

    // RemoteViews cannot load our bundled variable fonts in every launcher.
    // Render just the typography at the host's density and keep a spoken description.
    private static Bitmap render(Context c, State state, Deck.Card card, int width, int height) {
        int w = Math.max(140, Math.min(440, width));
        int h = Math.max(40, Math.min(210, height));
        float d = Math.min(c.getResources().getDisplayMetrics().density, 1024f / w);
        Bitmap image = Bitmap.createBitmap(Math.round(w*d), Math.round(h*d), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(image);
        if (card == null) {
            TextPaint pen = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            pen.setTypeface(Faces.get(c,state.family,Typeface.ITALIC));
            pen.setColor(MainActivity.SOFT);
            pen.setTextSize(Math.min(16*d,image.getWidth()/13f));
            pen.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("No words remaining",image.getWidth()/2f,
                    (image.getHeight()-pen.ascent()-pen.descent())/2f,pen);
            return image;
        }
        Deck.Word word = card.word;
        String[] strings = {word.name, "(" + word.displayType() + ") " + word.meanings[card.sense],
                "(" + word.examples[card.sense] + ")"};
        int[] styles = {Typeface.BOLD, Typeface.NORMAL, Typeface.ITALIC};
        int[] colors = {MainActivity.INK, MainActivity.INK, MainActivity.SOFT};
        boolean compact = h < 120 && w >= 2*h;
        float[] sizes = compact ? new float[]{22, 15, 13} : new float[]{29, 18, 14};
        int inner = Math.round((w - Math.min(44, w * .16f))*d);
        StaticLayout[] lines = new StaticLayout[3];
        float scale = compact ? Math.min(1.12f, w/235f)
                : Math.min(1.14f, Math.min(w / 240f, h / 134f));
        // On shallow launcher grids, share the first line to keep the example legible.
        boolean inline = compact && h < 70 && word.name.length() + strings[1].length() < 34;
        float space = 0;
        float gap, total;
        // Fit Large first so that a smaller choice never grows back to fill the available space.
        State.WidgetSize preset = State.WidgetSize.LARGE;
        while (true) {
            gap = (compact ? 2.5f : 7f)*d*scale;
            total = 0;
            for (int i = 0; i < 3; i++) {
                TextPaint pen = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
                pen.setColor(colors[i]);
                pen.setTypeface(Faces.get(c, state.family, styles[i]));
                pen.setTextSize(sizes[i]*scale*d*(i == 0 ? preset.word : preset.detail));
                int span = inline && i < 2 ? (int)Math.ceil(pen.measureText(strings[i])) + 2 : inner;
                lines[i] = StaticLayout.Builder.obtain(strings[i], 0, strings[i].length(), pen, span)
                        .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(false).build();
                total += lines[i].getHeight();
            }
            boolean fits;
            if (inline) {
                space = 9*d*scale;
                total = lines[0].getHeight() + gap + lines[2].getHeight();
                fits = lines[0].getWidth()+space+lines[1].getWidth() <= inner && total <= h*d*.84f;
            } else {
                total += 2*gap;
                fits = total <= h*d*.81f && lines[0].getLineCount() <= (word.name.contains(" ") ? 2 : 1);
            }
            if (!fits && scale*.94f > .28f) {
                scale *= .94f;
            } else if (preset != state.widgetSize) {
                preset = state.widgetSize;
            } else {
                break;
            }
        }
        canvas.translate((image.getWidth()-inner)/2f, (image.getHeight()-total)/2f);
        if (inline) {
            canvas.save();
            canvas.translate((inner-lines[0].getWidth()-space-lines[1].getWidth())/2f, 0);
            lines[0].draw(canvas);
            canvas.translate(lines[0].getWidth()+space,
                    lines[0].getLineBaseline(0)-lines[1].getLineBaseline(0));
            lines[1].draw(canvas);
            canvas.restore();
            canvas.translate(0, lines[0].getHeight()+gap);
            lines[2].draw(canvas);
            return image;
        }
        for (StaticLayout line : lines) {
            line.draw(canvas);
            canvas.translate(0, line.getHeight()+gap);
        }
        return image;
    }

    static void sync(Context c) {
        AppWidgetManager manager = AppWidgetManager.getInstance(c);
        int[] ids = manager.getAppWidgetIds(new ComponentName(c, WordWidget.class));
        if (ids.length == 0) return;
        State state = new State(c);
        Deck.Card card = state.previewForWidget();
        Intent open = new Intent(c, MainActivity.class).setAction("se.ord.OPEN")
                .putExtra("card", card == null ? "" : card.key());
        PendingIntent tap = PendingIntent.getActivity(c, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        for (int id : ids) {
            Bundle opts = manager.getAppWidgetOptions(id);
            int width = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 260);
            int height = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 72);
            RemoteViews view = new RemoteViews(c.getPackageName(), R.layout.widget);
            view.setImageViewBitmap(R.id.word, render(c, state, card, width, height));
            view.setContentDescription(R.id.word, card == null ? "No words remaining" : card.word.name + ", " + card.word.displayType() + " "
                    + card.word.meanings[card.sense] + ". " + card.word.examples[card.sense]);
            view.setOnClickPendingIntent(R.id.word, tap);
            manager.updateAppWidget(id, view);
        }
        c.getSystemService(AlarmManager.class).setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP, state.next(), alarm(c));
    }
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle opts) {
        sync(c);
    }
    @Override public void onReceive(Context c, Intent intent) {
        if (REFRESH.equals(intent.getAction())) sync(c);
        else super.onReceive(c, intent);
    }
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { sync(c); }
    @Override public void onDisabled(Context c) { c.getSystemService(AlarmManager.class).cancel(alarm(c)); }
}
