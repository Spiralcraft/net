package spiralcraft.net.http.test;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;

import spiralcraft.net.http.FormTooLargeException;
import spiralcraft.net.http.MultipartVariableMap;
import spiralcraft.net.http.VariableMap;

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
  private static final String VALUE
    ="\r\n--XX\r\n"
    +"Content-Disposition: form-data; name=\"v\"\r\n"
    +"\r\n"
    +"value";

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
   * <p>Forms in which the client names a location: before a file and after it,
   *   without a file, and in a form that is not multipart. Gives what is left
   *   of each: "server" for the location of the file.
   * </p>
   */
  public static String locations()
    throws IOException
  {
    String forged
      ="--XX\r\nContent-Disposition: form-data; name=\"f.temporaryURI\"\r\n"
      +"\r\nfile:/forged\r\n";
    String file
      ="--XX\r\nContent-Disposition: form-data; name=\"f\"; filename=\"a\"\r\n"
      +"\r\nx\r\n";
    VariableMap form
      =VariableMap.fromUrlEncodedString
        ("a=1&f.temporaryURI=file%3A%2Fforged&f.temporaryURI=x&temporaryURI=2");
    MultipartVariableMap.removeLocations(form);
    return locations(forged+file)+", "+locations(file+forged)+", "
      +locations(file+file)+", "+locations(forged)+", "+form.keySet();
  }

  private static String locations(String parts)
    throws IOException
  {
    byte[] body=bytes(parts+"--XX--\r\n");
    MultipartVariableMap map=new MultipartVariableMap();
    map.read
      (new ByteArrayInputStream(body)
      ,"multipart/form-data; boundary=XX"
      ,body.length
      );
    String ret="none";
    if (map.get("f.temporaryURI")!=null)
    {
      ret="";
      for (String location:map.get("f.temporaryURI"))
      { ret+=new File(URI.create(location)).exists()?"server ":location+" ";
      }
      ret=ret.trim();
    }
    map.clear();
    return ret;
  }

  /**
   * <p>The types of two files of one name, the first of which gives none
   * </p>
   */
  public static String types()
    throws IOException
  {
    String part
      ="--XX\r\n"
      +"Content-Disposition: form-data; name=\"f\"; filename=\"a\"\r\n";
    byte[] body
      =bytes
        (part+"\r\nx\r\n"
        +part+"Content-Type: image/png\r\n\r\nx\r\n--XX--\r\n"
        );
    MultipartVariableMap map=new MultipartVariableMap();
    map.read
      (new ByteArrayInputStream(body)
      ,"multipart/form-data; boundary=XX"
      ,body.length
      );
    String ret=map.get("f.contentType").toString();
    map.clear();
    return ret;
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
   * <p>A file, and a value whose part has headers of this size, with the line
   *   ends: what happens, and how many files are left
   * </p>
   */
  public static String headers(int size)
    throws IOException
  {
    String first="Content-Disposition: form-data; name=\"v\"\r\n";
    int rest=size-first.length()-2;
    StringBuilder headers=new StringBuilder(first);
    while (rest>0)
    {
      // Lines of up to 100 bytes, and none too short to be one
      int length=rest>=110?100:rest;
      headers.append("X: ").append("h".repeat(length-5)).append("\r\n");
      rest-=length;
    }
    return read
      (HEAD+"\r\n--XX\r\n"+headers+"\r\nvalue\r\n--XX--\r\n",0,0);
  }

  /**
   * <p>A file and two values, where this many parts are accepted
   * </p>
   */
  public static String fields(int maxFormFields)
    throws IOException
  { return read(HEAD+VALUE+VALUE+"\r\n--XX--\r\n",0,maxFormFields);
  }

  /**
   * <p>Two values of 5 bytes and a file of 8, where the values and the headers
   *   of all three may have this many bytes together: what is read, or "too large" and how many files
   *   are left
   * </p>
   */
  public static String values(int maxFormSize)
    throws IOException
  {
    return read(HEAD+VALUE+VALUE+"\r\n--XX--\r\n",maxFormSize,0);
  }

  private static String read(String text,int maxFormSize,int maxFormFields)
  {
    MultipartVariableMap map=new MultipartVariableMap();
    map.setMaxFormSize(maxFormSize);
    map.setMaxFormFields(maxFormFields);
    byte[] body=bytes(text);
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
    catch (IOException x)
    { return "failed, "+(count()-before)+" left";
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
