package com.gso.videostudio;

import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import androidx.media3.transformer.EditedMediaItem;
import androidx.media3.transformer.ExportException;
import androidx.media3.transformer.ExportResult;
import androidx.media3.transformer.Transformer;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {
    private static final int BG = Color.rgb(9, 10, 13), PANEL = Color.rgb(20, 22, 28);
    private static final int ORANGE = Color.rgb(255, 106, 0), WHITE = Color.WHITE, MUTED = Color.rgb(155, 160, 170);
    private final ArrayList<Clip> clips = new ArrayList<>();
    private ExoPlayer player;
    private PlayerView playerView;
    private LinearLayout clipList, root;
    private TextView selectedTitle, durationLabel, statusLabel;
    private SeekBar trimStart, trimEnd;
    private Button exportButton;
    private int selected = -1;
    private long clipDurationMs = 0;
    private long trimStartMs = 0, trimEndMs = 0;
    private Transformer transformer;
    private boolean exporting = false;

    private final ActivityResultLauncher<String[]> pickVideos = registerForActivityResult(
        new ActivityResultContracts.OpenMultipleDocuments(), this::onVideosPicked);

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        player = new ExoPlayer.Builder(this).build();
        buildInterface();
    }

    private void buildInterface() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(16), dp(10), dp(16), dp(12));
        setContentView(root);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setOrientation(LinearLayout.HORIZONTAL);
        TextView brand = text("GSO", 25, WHITE, true);
        TextView studio = text(" VIDEO STUDIO", 18, ORANGE, true);
        header.addView(brand); header.addView(studio);
        TextView pro = text("PRO EDITOR", 10, MUTED, true);
        pro.setPadding(dp(9), dp(6), dp(9), dp(6));
        pro.setBackground(round(PANEL, 12));
        header.addView(pro, new LinearLayout.LayoutParams(-2, -2));
        root.addView(header);
        root.addView(text("Edição de vídeo • projetos locais", 12, MUTED, false));

        playerView = new PlayerView(this);
        playerView.setPlayer(player);
        playerView.setUseController(true);
        playerView.setBackgroundColor(Color.BLACK);
        playerView.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 1.15f));
        LinearLayout.LayoutParams pv = (LinearLayout.LayoutParams) playerView.getLayoutParams();
        pv.topMargin = dp(14); pv.bottomMargin = dp(12);
        root.addView(playerView, pv);

        LinearLayout tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.HORIZONTAL);
        Button add = button("+  ADICIONAR VÍDEOS", true);
        add.setOnClickListener(v -> pickVideos.launch(new String[]{"video/*"}));
        tools.addView(add, new LinearLayout.LayoutParams(0, dp(48), 1));
        Button play = button("PRÉVIA", false);
        play.setOnClickListener(v -> { if (player.isPlaying()) player.pause(); else player.play(); });
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(dp(104), dp(48));
        pp.leftMargin = dp(8); tools.addView(play, pp);
        root.addView(tools);

        root.addView(sectionTitle("TIMELINE", "CLIPES"));
        clipList = new LinearLayout(this);
        clipList.setOrientation(LinearLayout.VERTICAL);
        clipList.setPadding(dp(10), dp(8), dp(10), dp(8));
        clipList.setBackground(round(PANEL, 14));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, dp(112));
        clp.topMargin = dp(8); clp.bottomMargin = dp(12);
        root.addView(clipList, clp);
        renderClips();

        selectedTitle = text("Selecione um clipe para editar", 14, WHITE, true);
        root.addView(selectedTitle);
        durationLabel = text("INÍCIO 00:00  •  FIM 00:00", 11, MUTED, false);
        root.addView(durationLabel);
        trimStart = new SeekBar(this); trimEnd = new SeekBar(this);
        trimStart.setMax(1000); trimEnd.setMax(1000);
        trimStart.setProgressTintList(android.content.res.ColorStateList.valueOf(ORANGE));
        trimEnd.setProgressTintList(android.content.res.ColorStateList.valueOf(ORANGE));
        root.addView(trimStart); root.addView(trimEnd);
        trimStart.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) { if(user && clipDurationMs>0) { trimStartMs=Math.min(clipDurationMs-500, clipDurationMs*p/1000); if(trimStartMs>=trimEndMs) trimStartMs=Math.max(0,trimEndMs-500); updateTrimLabels(); } }
            public void onStartTrackingTouch(SeekBar s) {} public void onStopTrackingTouch(SeekBar s) {}
        });
        trimEnd.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) { if(user && clipDurationMs>0) { trimEndMs=Math.max(500,clipDurationMs*p/1000); if(trimEndMs<=trimStartMs) trimEndMs=Math.min(clipDurationMs,trimStartMs+500); updateTrimLabels(); } }
            public void onStartTrackingTouch(SeekBar s) {} public void onStopTrackingTouch(SeekBar s) {}
        });

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        Button earlier = button("←", false), later = button("→", false), remove = button("REMOVER", false);
        earlier.setOnClickListener(v -> moveClip(-1)); later.setOnClickListener(v -> moveClip(1));
        remove.setOnClickListener(v -> removeClip());
        actions.addView(earlier, new LinearLayout.LayoutParams(dp(52), dp(44)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(52), dp(44)); lp.leftMargin=dp(6); actions.addView(later,lp);
        lp = new LinearLayout.LayoutParams(0, dp(44), 1); lp.leftMargin=dp(6); actions.addView(remove,lp);
        root.addView(actions);

        exportButton = button("EXPORTAR VÍDEO  •  MP4", true);
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(-1, dp(52)); ep.topMargin=dp(12);
        root.addView(exportButton, ep);
        exportButton.setOnClickListener(v -> exportSelected());
        statusLabel = text("Seus arquivos permanecem no dispositivo.", 11, MUTED, false);
        statusLabel.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2); sl.topMargin=dp(7); root.addView(statusLabel,sl);
    }

    private void onVideosPicked(java.util.List<Uri> uris) {
        if (uris == null || uris.isEmpty()) return;
        for (Uri uri : uris) {
            try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) {}
            String name = displayName(uri);
            long duration = readDuration(uri);
            clips.add(new Clip(uri, name, duration));
        }
        if (selected < 0 && !clips.isEmpty()) selectClip(0); else renderClips();
        statusLabel.setText(uris.size() + " arquivo(s) adicionado(s) à timeline.");
    }

    private String displayName(Uri uri) {
        try (Cursor c=getContentResolver().query(uri, new String[]{MediaStore.MediaColumns.DISPLAY_NAME}, null, null, null)) {
            if(c!=null && c.moveToFirst()) return c.getString(0);
        } catch(Exception ignored) {}
        return "Vídeo " + (clips.size()+1);
    }

    private long readDuration(Uri uri) {
        MediaMetadataRetriever mmr = new MediaMetadataRetriever();
        try { mmr.setDataSource(this, uri); String d=mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION); return d==null?0:Long.parseLong(d); }
        catch(Exception e) { return 0; } finally { try { mmr.release(); } catch(Exception ignored) {} }
    }

    private void selectClip(int index) {
        if(index<0 || index>=clips.size()) return;
        selected=index; Clip c=clips.get(index);
        player.setMediaItem(MediaItem.fromUri(c.uri)); player.prepare(); player.pause();
        clipDurationMs=c.duration; trimStartMs=0; trimEndMs=clipDurationMs;
        selectedTitle.setText(c.name);
        trimStart.setProgress(0); trimEnd.setProgress(1000);
        trimStart.setEnabled(clipDurationMs>0); trimEnd.setEnabled(clipDurationMs>0);
        updateTrimLabels(); renderClips();
    }

    private void updateTrimLabels() {
        durationLabel.setText("INÍCIO " + time(trimStartMs) + "   •   FIM " + time(trimEndMs) + "   •   " + time(Math.max(0,trimEndMs-trimStartMs)));
    }

    private void renderClips() {
        if(clipList==null) return;
        clipList.removeAllViews();
        if(clips.isEmpty()) {
            TextView empty=text("Sua timeline está vazia. Toque em ADICIONAR VÍDEOS.",12,MUTED,false);
            empty.setGravity(Gravity.CENTER); clipList.addView(empty,new LinearLayout.LayoutParams(-1,-1)); return;
        }
        for(int i=0;i<clips.size();i++) {
            final int index=i; Clip c=clips.get(i);
            Button item=button((i==selected?"▰  ":"")+(i+1)+". "+c.name+"   "+time(c.duration),i==selected);
            item.setGravity(Gravity.CENTER_VERTICAL|Gravity.LEFT);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(40)); p.bottomMargin=dp(5);
            clipList.addView(item,p); item.setOnClickListener(v->selectClip(index));
        }
    }

    private void moveClip(int delta) {
        int target=selected+delta;
        if(selected<0 || target<0 || target>=clips.size()) return;
        Collections.swap(clips,selected,target); selected=target; renderClips();
    }

    private void removeClip() {
        if(selected<0 || selected>=clips.size()) return;
        clips.remove(selected); player.stop();
        if(clips.isEmpty()) { selected=-1; clipDurationMs=0; selectedTitle.setText("Selecione um clipe para editar"); durationLabel.setText("INÍCIO 00:00  •  FIM 00:00"); trimStart.setProgress(0); trimEnd.setProgress(0); }
        else selectClip(Math.min(selected,clips.size()-1));
        renderClips();
    }

    private void exportSelected() {
        if(exporting) return;
        if(selected<0 || selected>=clips.size()) { toast("Adicione e selecione um vídeo primeiro."); return; }
        Clip c=clips.get(selected);
        long start=trimStartMs, end=trimEndMs;
        if(c.duration<=0 || end<=start) { toast("Não foi possível ler a duração deste vídeo."); return; }
        File output=new File(getExternalFilesDir(Environment.DIRECTORY_MOVIES),"GSO_"+System.currentTimeMillis()+".mp4");
        MediaItem item=new MediaItem.Builder().setUri(c.uri)
            .setClippingConfiguration(new MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(start).setEndPositionMs(end).build()).build();
        EditedMediaItem edited=new EditedMediaItem.Builder(item).build();
        transformer=new Transformer.Builder(this).addListener(new Transformer.Listener() {
            @Override public void onCompleted(androidx.media3.transformer.Composition composition, ExportResult result) {
                exporting=false; exportButton.setEnabled(true); exportButton.setText("EXPORTAR VÍDEO  •  MP4");
                saveToGallery(output);
            }
            @Override public void onError(androidx.media3.transformer.Composition composition, ExportResult result, ExportException exception) {
                exporting=false; exportButton.setEnabled(true); exportButton.setText("EXPORTAR VÍDEO  •  MP4");
                statusLabel.setText("Falha na exportação: "+exception.getErrorCodeName()); toast("Erro ao exportar. Tente outro vídeo.");
            }
        }).build();
        exporting=true; exportButton.setEnabled(false); exportButton.setText("EXPORTANDO…");
        statusLabel.setText("Renderizando vídeo no dispositivo. Não feche o app.");
        try { transformer.start(edited,output.getAbsolutePath()); }
        catch(Exception e) { exporting=false; exportButton.setEnabled(true); exportButton.setText("EXPORTAR VÍDEO  •  MP4"); statusLabel.setText("Não foi possível iniciar a exportação."); }
    }

    private void saveToGallery(File file) {
        try {
            ContentValues values=new ContentValues();
            values.put(MediaStore.Video.Media.DISPLAY_NAME,file.getName());
            values.put(MediaStore.Video.Media.MIME_TYPE,"video/mp4");
            values.put(MediaStore.Video.Media.RELATIVE_PATH,Environment.DIRECTORY_MOVIES+"/GSO Video Studio");
            Uri dest=getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,values);
            if(dest==null) throw new Exception("MediaStore indisponível");
            try(java.io.InputStream in=new java.io.FileInputStream(file); java.io.OutputStream out=getContentResolver().openOutputStream(dest)) {
                byte[] buffer=new byte[8192]; int n; while((n=in.read(buffer))>0) out.write(buffer,0,n);
            }
            file.delete();
            statusLabel.setText("Exportação concluída • salvo em Filmes/GSO Video Studio");
            toast("Vídeo exportado para a galeria!");
        } catch(Exception e) {
            statusLabel.setText("Exportado no armazenamento privado do app: "+file.getAbsolutePath());
            toast("Exportado. Verifique a pasta do app.");
        }
    }

    private TextView sectionTitle(String a,String b) {
        LinearLayout row=new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
        TextView left=text(a,12,WHITE,true); row.addView(left);
        TextView right=text(b,10,ORANGE,true); right.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
        row.addView(right,new LinearLayout.LayoutParams(0,-2,1));
        root.addView(row); return left;
    }
    private Button button(String label, boolean primary) {
        Button b=new Button(this); b.setText(label); b.setTextSize(12); b.setAllCaps(false); b.setTextColor(WHITE);
        b.setBackground(round(primary?ORANGE:PANEL,12)); b.setPadding(dp(10),0,dp(10),0); return b;
    }
    private TextView text(String s,int size,int color,boolean bold) {
        TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if(bold)t.setTypeface(null,android.graphics.Typeface.BOLD); return t;
    }
    private android.graphics.drawable.GradientDrawable round(int color,int radius) {
        android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private int dp(int v) { return (int)(v*getResources().getDisplayMetrics().density+0.5f); }
    private String time(long ms) { long s=Math.max(0,ms/1000); return String.format(Locale.US,"%02d:%02d",s/60,s%60); }
    private void toast(String s) { Toast.makeText(this,s,Toast.LENGTH_LONG).show(); }
    @Override protected void onDestroy() { if(transformer!=null && exporting) transformer.cancel(); if(player!=null) player.release(); super.onDestroy(); }

    private static class Clip {
        final Uri uri; final String name; final long duration;
        Clip(Uri u,String n,long d) { uri=u; name=n; duration=d; }
    }
}
