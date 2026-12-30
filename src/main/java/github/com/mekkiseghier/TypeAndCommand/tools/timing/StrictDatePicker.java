package github.com.mekkiseghier.TypeAndCommand.tools.timing;

import javafx.event.ActionEvent;
import javafx.scene.control.DatePicker;
import javafx.scene.control.TextFormatter;
import javafx.util.StringConverter;

import java.time.LocalDate;

/**
 * Constrains an editable DatePicker to valid real dates and never allows a null value.
 */
public final class StrictDatePicker {

    private static final DateInput.Order ORDER = DateInput.localeOrder();

    private StrictDatePicker() {
    }

    public static void install( DatePicker picker ) {
        picker.setEditable( true );

        picker.setConverter( new StringConverter<>() {
            @Override
            public String toString( LocalDate date ) {
                return DateInput.format( date, ORDER );
            }

            @Override
            public LocalDate fromString( String text ) {
                LocalDate parsed = DateInput.parse( text, ORDER );
                return parsed != null ? parsed : picker.getValue();
            }
        } );

        if ( picker.getValue() == null ) {
            picker.setValue( LocalDate.now() );
        }
        picker.valueProperty().addListener( ( obs, old, now ) -> {
            if ( now == null ) {
                picker.setValue( old != null ? old : LocalDate.now() );
            }
        } );
        picker.getEditor().setText( DateInput.format( picker.getValue(), ORDER ) );

        Runnable commit = () -> {
            LocalDate parsed = DateInput.parse( picker.getEditor().getText(), ORDER );
            if ( parsed != null ) {
                picker.setValue( parsed );
            }
            picker.getEditor().setText( DateInput.format( picker.getValue(), ORDER ) );
        };
        picker.getEditor().focusedProperty().addListener( ( obs, was, now ) -> {
            if ( !now ) {
                commit.run();
            }
        } );
        picker.getEditor().addEventHandler( ActionEvent.ACTION, e -> commit.run() );

        picker.getEditor().textProperty().addListener( ( obs, old, text ) ->
                picker.getEditor().setStyle( DateInput.parse( text, ORDER ) == null ? "-fx-text-fill: #ff5555;" : "" )
        );

        picker.getEditor().setTextFormatter( new TextFormatter<String>( change -> {
            String s = change.getControlNewText();
            if ( s.length() > 10 ) {
                return null;
            }
            for ( char c : s.toCharArray() ) {
                if ( !Character.isDigit( c ) && "/-. ".indexOf( c ) < 0 ) {
                    return null;
                }
            }
            return change;
        } ) );
    }
}
