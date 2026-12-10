import jamiebalfour.zpe.plugin.NativePlugin;
import jamiebalfour.zpe.plugin.ObjectHandle;
import jamiebalfour.zpe.plugin.PluginDescriptor;
import jamiebalfour.zpe.plugin.PluginInfo;
import jamiebalfour.zpe.plugin.Value;
import org.fusesource.mqtt.client.BlockingConnection;
import org.fusesource.mqtt.client.MQTT;
import org.fusesource.mqtt.client.QoS;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** MQTT plugin implemented against ZPE's host-neutral Java SDK. */
public final class MqttSdkPlugin implements NativePlugin {
  private final AtomicLong next = new AtomicLong(1);
  private final Map<Long, MqttState> states = new ConcurrentHashMap<>();
  private final PluginDescriptor descriptor = createDescriptor();

  @Override public PluginInfo info() { return new PluginInfo("libMQTT", "1.0", "", PluginInfo.OBJECTS); }
  @Override public PluginDescriptor descriptor() { return descriptor; }

  @Override public Value construct(String type, List<Value> arguments) {
    if (!"mqtt".equals(type)) throw new IllegalArgumentException("Objects of type '" + type + "' cannot be constructed directly.");
    long handle = next.getAndIncrement();
    states.put(handle, new MqttState());
    return Value.object(new ObjectHandle(handle));
  }

  @Override public Value method(ObjectHandle handle, String type, String method, List<Value> arguments) {
    MqttState state = states.get(handle.value());
    if (state == null) throw new IllegalStateException("Unknown MQTT object handle.");
    if ("connect".equals(method)) {
      try {
        MQTT mqtt = new MQTT();
        mqtt.setHost(string(arguments, 0), (int) number(arguments, 1));
        mqtt.setUserName(string(arguments, 2));
        mqtt.setPassword(string(arguments, 3));
        state.connection = mqtt.blockingConnection();
        state.connection.connect();
        return Value.bool(true);
      } catch (Exception exception) {
        return Value.bool(false);
      }
    }
    if ("publish".equals(method)) {
      try {
        if (state.connection == null) return Value.bool(false);
        state.connection.publish(string(arguments, 0), string(arguments, 1).getBytes(), QoS.AT_LEAST_ONCE, false);
        return Value.bool(true);
      } catch (Exception exception) {
        return Value.bool(false);
      }
    }
    throw new IllegalArgumentException("Unknown method '" + method + "' on " + type + ".");
  }

  @Override public void release(ObjectHandle handle, String type) {
    MqttState state = states.remove(handle.value());
    if (state != null && state.connection != null) {
      try { state.connection.disconnect(); } catch (Exception ignored) { }
    }
  }

  private static String string(List<Value> values, int index) { return String.valueOf(values.get(index).value()); }
  private static long number(List<Value> values, int index) { return ((Number) values.get(index).value()).longValue(); }

  private static PluginDescriptor createDescriptor() {
    List<PluginDescriptor.Method> methods = List.of(
        new PluginDescriptor.Method("connect", List.of(
            new PluginDescriptor.Parameter("ip", "string", false),
            new PluginDescriptor.Parameter("port", "number", false),
            new PluginDescriptor.Parameter("username", "string", false),
            new PluginDescriptor.Parameter("password", "string", false)), "boolean"),
        new PluginDescriptor.Method("publish", List.of(
            new PluginDescriptor.Parameter("topic", "string", false),
            new PluginDescriptor.Parameter("message", "string", false)), "boolean"));
    return PluginDescriptor.builder("libMQTT", "1.0")
        .capabilities(PluginInfo.OBJECTS)
        .object(new PluginDescriptor.ObjectType("mqtt", List.of(), List.of(), methods))
        .build();
  }

  private static final class MqttState {
    BlockingConnection connection;
  }
}
