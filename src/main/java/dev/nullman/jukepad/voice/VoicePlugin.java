package dev.nullman.jukepad.voice;

import java.io.IOException;
import java.io.OutputStream;
import java.util.UUID;
import java.util.function.Function;

import javax.sound.sampled.AudioFormat;

import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatClientApi;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VolumeCategory;
import de.maxhenkel.voicechat.api.audiochannel.ClientStaticAudioChannel;
import de.maxhenkel.voicechat.api.events.ClientVoicechatConnectionEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MergeClientSoundEvent;
import de.maxhenkel.voicechat.api.mp3.Mp3Encoder;
import de.maxhenkel.voicechat.api.opus.OpusDecoder;
import dev.nullman.jukepad.Core;
import dev.nullman.jukepad.JukePad;
import dev.nullman.jukepad.audio.Mixer;
import dev.nullman.jukepad.config.Settings;
import dev.nullman.jukepad.download.Codecs;

/** Puts the sounds into the microphone stream and lets the user hear them too. */
public final class VoicePlugin implements VoicechatPlugin {

    private static final int BLOCK = 960;
    private static final String CATEGORY = "jukepad";

    private volatile ClientStaticAudioChannel speaker;
    private VolumeCategory category;

    @Override
    public String getPluginId() {
        return JukePad.ID;
    }

    @Override
    public void initialize(VoicechatApi api) {
        JukePad.core().codecs(new VoiceCodecs(api));
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(ClientVoicechatConnectionEvent.class, this::onConnection);
        registration.registerEvent(MergeClientSoundEvent.class, this::onMicrophone);
    }

    private void onConnection(ClientVoicechatConnectionEvent event) {
        VoicechatClientApi api = event.getVoicechat();
        Core core = JukePad.core();
        if (event.isConnected()) {
            category = api.volumeCategoryBuilder()
                    .setId(CATEGORY)
                    .setName("JukePad")
                    .setNameTranslationKey("jukepad.category")
                    .setDescriptionTranslationKey("jukepad.category.about")
                    .build();
            api.registerClientVolumeCategory(category);
            ClientStaticAudioChannel channel = api.createStaticAudioChannel(UUID.randomUUID());
            if (channel != null) {
                channel.setCategory(CATEGORY);
            }
            speaker = channel;
            core.voice(api::isMuted, api::isDisabled);
        } else {
            core.voice(null, null);
            speaker = null;
            if (category != null) {
                api.unregisterClientVolumeCategory(category.getId());
                category = null;
            }
        }
    }

    /** Called every 20 ms on the microphone thread, whether the user talks or not. */
    private void onMicrophone(MergeClientSoundEvent event) {
        Core core = JukePad.core();
        Settings settings = core.settings();
        int[] sounds = new int[BLOCK];
        int[] live = new int[BLOCK];
        boolean anySound = core.mixer().mixInto(sounds);
        boolean anyLive = core.live().mixInto(live, settings.liveVolume);

        ClientStaticAudioChannel channel = speaker;
        if (anySound && settings.hearSelf && channel != null) {
            channel.play(Mixer.toSamples(sounds, settings.ownVolume));
        }
        if ((anySound || anyLive) && (settings.playWhileMuted || !event.getVoicechat().isMuted())) {
            for (int i = 0; i < BLOCK; i++) {
                sounds[i] = Math.round(sounds[i] * settings.othersVolume) + live[i];
            }
            event.mergeAudio(Mixer.toSamples(sounds, 1));
        }
    }

    private record VoiceCodecs(VoicechatApi api) implements Codecs {

        @Override
        public Function<byte[], short[]> openOpus() {
            OpusDecoder decoder = api.createDecoder();
            return decoder == null ? null : decoder::decode;
        }

        @Override
        public Writer openMp3(OutputStream out) {
            Mp3Encoder encoder = api.createMp3Encoder(new AudioFormat(48_000, 16, 1, true, false), 160, 3, out);
            if (encoder == null) {
                return null;
            }
            return new Writer() {
                @Override
                public void write(short[] samples) throws IOException {
                    encoder.encode(samples);
                }

                @Override
                public void close() throws IOException {
                    encoder.close();
                }
            };
        }
    }
}
