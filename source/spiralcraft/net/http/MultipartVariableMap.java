package spiralcraft.net.http;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.IOException;
import java.net.URI;

import spiralcraft.vfs.StreamUtil;

import java.util.LinkedList;

import spiralcraft.log.ClassLog;
import spiralcraft.io.NullOutputStream;
import spiralcraft.net.mime.MultipartParser;

public class MultipartVariableMap
  extends VariableMap
{
  private static final boolean DEBUG=false;
  
  private static final ClassLog log
    =ClassLog.getInstance(MultipartVariableMap.class);
  
  
  private static final int MAX_PART_HEADER_SIZE=16384;

  private static final String LOCATION_SUFFIX=".temporaryURI";

  private LinkedList<URI> tempFiles=new LinkedList<URI>();
  private String defaultPartEncoding="UTF-8";
  private long maxFormSize;
  private long formSize;
  private int maxFormFields;

  /**
   * <p>Remove the values which are named like the location of an uploaded file
   *   from a form that a client sent and that has no files, so that a location
   *   always comes from this class. A multipart form leaves them out when it
   *   is read.
   * </p>
   */
  public static void removeLocations(VariableMap form)
  { form.keySet().removeIf(name -> isLocation(name));
  }

  private static boolean isLocation(String name)
  { return name!=null && name.endsWith(LOCATION_SUFFIX);
  }

  /**
   * Create an empty MultipartVariableMap
   */
  public MultipartVariableMap()
  {
  }

  /**
   * <p>Read the MultipartVariableMap from a multipart input stream
   * </p>
   * 
   * @param in
   * @param contentType
   * @param contentLength
   * @throws IOException
   */
  public MultipartVariableMap
    (InputStream in
    ,String contentType
    ,int contentLength
    )
    throws IOException
  { read(in,contentType,contentLength);
  }
  
  public void setDefaultPartEncoding(String defaultPartEncoding)
  { this.defaultPartEncoding=defaultPartEncoding;
  }
  
  /**
   * <p>The most bytes that what is held in memory may have together: the
   *   values which are not files, and the headers of all parts, which give the
   *   names. No limit if 0, the default.
   * </p>
   */
  public void setMaxFormSize(long maxFormSize)
  { this.maxFormSize=maxFormSize;
  }

  /**
   * <p>The most parts, values and files, that are accepted. No limit if 0, the
   *   default.
   * </p>
   */
  public void setMaxFormFields(int maxFormFields)
  { this.maxFormFields=maxFormFields;
  }

  /**
   * <p>Read the parts of a multipart stream into this map. Files go to
   *   temporary files, which clear() deletes. When the stream can not be read
   *   to its end, the map is cleared.
   * </p>
   */
  public void read(InputStream in,String contentType,int contentLength)
    throws IOException
  {
    boolean complete=false;
    try
    {
      readParts(in,contentType,contentLength);
      complete=true;
    }
    finally
    {
      if (!complete)
      { clear();
      }
    }
  }

  private void readParts(InputStream in,String contentType,int contentLength)
    throws IOException
  {
    MultipartParser parser=new MultipartParser
      (in,contentType,contentLength,defaultPartEncoding);
    parser.setQuotableChars("\\\"");
    parser.setMaxHeaderSize(MAX_PART_HEADER_SIZE);
    int partCount=0;
    while (parser.nextPart())
    {
      if (maxFormFields>0 && ++partCount>maxFormFields)
      { throw FormTooLargeException.tooManyFields(maxFormFields);
      }
      addFormSize(parser.getHeaderSize());

      String name=parser.getPartName();      
      InputStream contentIn=parser.getInputStream();
      
      String partFilename=parser.getPartFilename();
      if (partFilename!=null)
      { 
        if (partFilename.length()>0)
        {
          // Fix IE mishegas- sends full windows specific path
          int slashPos=partFilename.lastIndexOf('\\');
          if (slashPos>-1)
          { partFilename=partFilename.substring(slashPos+1);
          }
          if (DEBUG)
          { log.fine("Filename: "+partFilename);
          }
        
          add(name+".filename",partFilename);
          String fileType=parser.getPartContentType();
          // The type is optional, and this is its default: RFC 7578, 4.4
          add(name+".contentType",fileType!=null?fileType:"text/plain");
          
        
          File tempFile=File.createTempFile("upload",null);
          tempFiles.add(tempFile.toURI());
          try (OutputStream out=new FileOutputStream(tempFile))
          { StreamUtil.copyRaw(contentIn, out, 8192);
          }
          add(name+LOCATION_SUFFIX,tempFile.toURI().toString());
          if (DEBUG)
          { log.fine("File: "+name+"="+partFilename+":"+tempFile.toURI());
          }
        }
        else
        { StreamUtil.copyRaw(contentIn,new NullOutputStream(),8192);
        }
      }
      else
      { 
        String partContentType=parser.getPartContentType();
        byte[] bytes=readValue(contentIn);
        
        String content
          =partContentType!=null
          ?new String(bytes,defaultPartEncoding)
          :new String(bytes,defaultPartEncoding)
          ;
//        log.fine(name+"="+content);
        // Only a file has a location, and it is the server that gives it
        if (!isLocation(name))
        { add(name,content);
        }
      }
    }
  }
  
  private byte[] readValue(InputStream in)
    throws IOException
  {
    ByteArrayOutputStream out=new ByteArrayOutputStream();
    byte[] buffer=new byte[8192];
    int count;
    while ((count=in.read(buffer,0,buffer.length))>=0)
    {
      addFormSize(count);
      out.write(buffer,0,count);
    }
    return out.toByteArray();
  }

  private void addFormSize(int count)
    throws FormTooLargeException
  {
    formSize+=count;
    if (maxFormSize>0 && formSize>maxFormSize)
    { throw new FormTooLargeException(maxFormSize);
    }
  }

  @Override
  public void clear()
  { 
    super.clear();
    for (URI uri:tempFiles)
    { new File(uri).delete();
    }
    tempFiles.clear();
  }
  
  
}
