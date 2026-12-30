package github.com.mekkiseghier.TypeAndCommand.util;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.IOException;
import java.net.URL;
import java.util.EnumMap;
import java.util.Map;

/**
 * Instance-based sound-effect service with mute/volume controls and clean resource shutdown.
 */
public final class AudioFX {
    public enum Effect {
        PING_PONG( "ping_pong.wav" ),
        ERASE( "erase.wav" ),
        JUMP( "jump.wav" ),
        CLICK( "press.wav" ),
        HOVER( "hover.wav" ),

        POWER_UP( "powerUp.wav" ),
        POWER_DOWN( "powerDown.wav" ),
        POP( "pop.wav" );

        private final String resourceName;

        Effect( String resourceName ) {
            this.resourceName = resourceName;
        }
    }

    private final Map<Effect, Clip> clips = new EnumMap<>( Effect.class );
    private volatile boolean enabled = true;
    private volatile double masterVolume = 1.0;

    public AudioFX() {
        for ( Effect effect : Effect.values() ) {
            Clip clip = loadClip( effect.resourceName );
            if ( clip != null ) {
                clips.put( effect, clip );
            }
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled( boolean enabled ) {
        this.enabled = enabled;
    }

    public double getMasterVolume() {
        return masterVolume;
    }

    public void setMasterVolume( double masterVolume ) {
        this.masterVolume = Math.max( 0.0, Math.min( 1.0, masterVolume ) );
    }

    public void play( Effect effect ) {
        play( effect, 1.0 );
    }

    public void play( Effect effect, double volumePercent ) {
        if ( !enabled || effect == null ) {
            return;
        }
        Clip clip = clips.get( effect );
        if ( clip == null ) {
            return;
        }
        double effective = Math.max( 0.0, Math.min( 1.0, volumePercent * masterVolume ) );
        if ( effective <= 0.001 ) {
            return;
        }
        try {
            if ( clip.isRunning() ) {
                clip.stop();
            }
            clip.setFramePosition( 0 );
            setVolume( clip, effective );
            clip.start();
        }
        catch ( RuntimeException ignored ) {
        }
    }

    public void shutdown() {
        for ( Clip clip : clips.values() ) {
            try {
                if ( clip.isRunning() ) {
                    clip.stop();
                }
                clip.close();
            }
            catch ( RuntimeException ignored ) {
            }
        }
        clips.clear();
    }

    private static Clip loadClip( String fileName ) {
        URL url = AudioFX.class.getResource( "/sounds/" + fileName );
        if ( url == null ) {
            return null;
        }
        try ( AudioInputStream audioIn = AudioSystem.getAudioInputStream( url ) ) {
            Clip clip = AudioSystem.getClip();
            clip.open( audioIn );
            return clip;
        }
        catch ( UnsupportedAudioFileException | IOException | LineUnavailableException | RuntimeException e ) {
            return null;
        }
    }

    private static void setVolume( Clip clip, double volumePercent ) {
        double clamped = Math.max( 0.0001, Math.min( 1.0, volumePercent ) );
        if ( clip.isControlSupported( FloatControl.Type.MASTER_GAIN ) ) {
            FloatControl gainControl = (FloatControl) clip.getControl( FloatControl.Type.MASTER_GAIN );
            float dB = (float) ( Math.log10( clamped ) * 20.0 );
            dB = Math.max( gainControl.getMinimum(), Math.min( dB, gainControl.getMaximum() ) );
            gainControl.setValue( dB );
        }
    }
}
