package spiralcraft.net.http.test;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;

import spiralcraft.net.http.FormTooLargeException;
import spiralcraft.net.http.MultipartVariableMap;

/**
 * <p>For MultipartFileTest.assy.xml: reads an upload of one file, and tells
 *   what became of its temporary file.
 * </p>
 */
public class MultipartFileCheck
{
  private static final String HEAD
    ="--XX\r\n"
    +"Content-Disposition: form-data; name=\"f\"; filename=\"a.txt\"\r\n"
    +"Content-Type: text/plain\r\n"
    +"\r\n"
    +"the file";

  /**
   * <p>A complete upload: its file is there with its content, and is gone when
   *   the map is cleared
   * </p>
   */
  public static String complete()
    throws IOException
  {
    MultipartVariableMap map=new MultipartVariableMap();
    byte[] body=bytes(HEAD+"\r\n--XX--\r\n");
    map.read
      (new ByteArrayInputStream(body)
      ,"multipart/form-data; boundary=XX"
      ,body.length
      );
    File file=new File(URI.create(map.getFirst("f.temporaryURI")));
    String ret=file.length()+" bytes, ";
    map.clear();
    return ret+(file.exists()?"left":"deleted");
  }

  /**
   * <p>An upload that ends too early: whether it fails, and how many files it
   *   leaves
   * </p>
   */
  public static String brokenOff(int missing)
    throws IOException
  {
    MultipartVariableMap map=new MultipartVariableMap();
    byte[] body=bytes(HEAD);
    int before=count();
    String ret="read, ";
    try
    {
      map.read
        (new ByteArrayInputStream(body)
        ,"multipart/form-data; boundary=XX"
        ,body.length+missing
        );
    }
    catch (IOException x)
    { ret="failed, ";
    }
    return ret+(count()-before)+" left";
  }

  /**
   * <p>Two values of 5 bytes and a file of 8, where the values may have this
   *   many bytes together: what is read, or "too large" and how many files
   *   are left
   * </p>
   */
  public static String values(int maxFormSize)
    throws IOException
  {
    MultipartVariableMap map=new MultipartVariableMap();
    map.setMaxFormSize(maxFormSize);
    String value
      ="\r\n--XX\r\n"
      +"Content-Disposition: form-data; name=\"v\"\r\n"
      +"\r\n"
      +"value";
    byte[] body=bytes(HEAD+value+value+"\r\n--XX--\r\n");
    int before=count();
    try
    {
      map.read
        (new ByteArrayInputStream(body)
        ,"multipart/form-data; boundary=XX"
        ,body.length
        );
    }
    catch (FormTooLargeException x)
    { return "too large, "+(count()-before)+" left";
    }
    String ret=map.get("v").size()+" values";
    map.clear();
    return ret;
  }

  private static byte[] bytes(String text)
  { return text.getBytes(StandardCharsets.ISO_8859_1);
  }

  private static int count()
  {
    return new File(System.getProperty("java.io.tmpdir")).listFiles
      ((dir,name) -> name.startsWith("upload") && name.endsWith(".tmp"))
        .length;
  }
}
