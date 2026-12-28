package spiralcraft.net.http;

import java.io.IOException;

/**
 * <p>A form is larger, or has more fields, than what is accepted. An HTTP
 *   server can answer it with a 413.
 * </p>
 */
public class FormTooLargeException
  extends IOException
{
  private static final long serialVersionUID=1L;

  public FormTooLargeException(long maxBytes)
  { super("The values of the form are over "+maxBytes+" bytes");
  }

  private FormTooLargeException(String message)
  { super(message);
  }

  public static FormTooLargeException tooManyFields(int maxFields)
  { return new FormTooLargeException
      ("The form has over "+maxFields+" fields");
  }
}
