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
  
  
  private LinkedList<URI> tempFiles=new LinkedList<URI>();
  private String defaultPartEncoding="UTF-8";
  private long maxFormSize;
  private long formSize;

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
   * <p>The most bytes that the values which are not files, and so are held in
   *   memory, may have together. No limit if 0, the default.
   * </p>
   */
  public void setMaxFormSize(long maxFormSize)
  { this.maxFormSize=maxFormSize;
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
//    int partNum=0;
    while (parser.nextPart())
    {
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
          add(name+".contentType",parser.getPartContentType());
          
        
          File tempFile=File.createTempFile("upload",null);
          tempFiles.add(tempFile.toURI());
          try (OutputStream out=new FileOutputStream(tempFile))
          { StreamUtil.copyRaw(contentIn, out, 8192);
          }
          add(name+".temporaryURI",tempFile.toURI().toString());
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
        add(name,content);
      }

//      partNum++;
      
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
      formSize+=count;
      if (maxFormSize>0 && formSize>maxFormSize)
      { throw new FormTooLargeException(maxFormSize);
      }
      out.write(buffer,0,count);
    }
    return out.toByteArray();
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
