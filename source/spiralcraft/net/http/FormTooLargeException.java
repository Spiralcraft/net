package spiralcraft.net.http;

import java.io.IOException;

/**
 * <p>The values of a form are larger than what is accepted. An HTTP server
 *   can answer it with a 413.
 * </p>
 */
public class FormTooLargeException
  extends IOException
{
  private static final long serialVersionUID=1L;

  public FormTooLargeException(long maxBytes)
  { super("The values of the form are over "+maxBytes+" bytes");
  }
}
