import java.net.*;
import java.nio.channels.*;
import java.io.IOException;
public class InetOnly extends sun.nio.ch.EPollSelectorProvider {
  public SocketChannel openSocketChannel(ProtocolFamily f) throws IOException {
    if (f==StandardProtocolFamily.UNIX) throw new UnsupportedOperationException();
    return super.openSocketChannel(f);
  }
  public ServerSocketChannel openServerSocketChannel(ProtocolFamily f) throws IOException {
    if (f==StandardProtocolFamily.UNIX) throw new UnsupportedOperationException();
    return super.openServerSocketChannel(f);
  }
}
