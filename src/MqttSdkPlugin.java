import jamiebalfour.zpe.plugin.*;
import org.fusesource.mqtt.client.*;

import java.util.List;
import java.util.Map;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * MQTT plugin implemented against ZPE's host-neutral Java SDK.
 */
public final class MqttSdkPlugin implements NativePlugin {
  private final AtomicLong next = new AtomicLong(1);
  private final Map<Long, MqttState> states = new ConcurrentHashMap<>();
  private final PluginDescriptor descriptor = createDescriptor();

  private static String string(List<Value> values, int index) {
    return String.valueOf(values.get(index).value());
  }

  private static long number(List<Value> values, int index) {
    return ((Number) values.get(index).value()).longValue();
  }

  private static QoS qos(List<Value> values, int index) {
    switch ((int) number(values, index)) {
      case 0:
        return QoS.AT_MOST_ONCE;
      case 1:
        return QoS.AT_LEAST_ONCE;
      case 2:
        return QoS.EXACTLY_ONCE;
      default:
        throw new IllegalArgumentException("MQTT QoS must be 0, 1, or 2.");
    }
  }

  private static PluginDescriptor createDescriptor() {
    List<PluginDescriptor.Method> methods = List.of(new PluginDescriptor.Method("connect", List.of(new PluginDescriptor.Parameter("ip", "string", false), new PluginDescriptor.Parameter("port", "number", false), new PluginDescriptor.Parameter("username", "string", false), new PluginDescriptor.Parameter("password", "string", false)), "boolean"), new PluginDescriptor.Method("disconnect", List.of(), "boolean"), new PluginDescriptor.Method("last_error", List.of(), "string"), new PluginDescriptor.Method("publish", List.of(new PluginDescriptor.Parameter("topic", "string", false), new PluginDescriptor.Parameter("message", "string", false)), "boolean"), new PluginDescriptor.Method("subscribe", List.of(new PluginDescriptor.Parameter("topic", "string", false), new PluginDescriptor.Parameter("qos", "number", false)), "boolean"), new PluginDescriptor.Method("unsubscribe", List.of(new PluginDescriptor.Parameter("topic", "string", false)), "boolean"), new PluginDescriptor.Method("receive", List.of(new PluginDescriptor.Parameter("timeout", "number", false)), "list"));
    return PluginDescriptor.builder("libMQTT", "1.0").capabilities(PluginInfo.OBJECTS).object(new PluginDescriptor.ObjectType("mqtt", List.of(), List.of(), methods)).build();
  }

  @Override
  public PluginInfo info() {
    return new PluginInfo("libMQTT", "1.0", "", PluginInfo.OBJECTS);
  }

  @Override
  public PluginDescriptor descriptor() {
    return descriptor;
  }

  @Override
  public Value construct(String type, List<Value> arguments) {
    if (!"mqtt".equals(type)) {
      throw new IllegalArgumentException("Objects of type '" + type + "' cannot be constructed directly.");
    }
    long handle = next.getAndIncrement();
    states.put(handle, new MqttState());
    return Value.object(new ObjectHandle(handle));
  }

  @Override
  public Value method(ObjectHandle handle, String type, String method, List<Value> arguments) {
    MqttState state = states.get(handle.value());
    if (state == null) {
      throw new IllegalStateException("Unknown MQTT object handle.");
    }
    if ("connect".equals(method)) {
      try {
        disconnect(state);
        MQTT mqtt = new MQTT();
        mqtt.setHost(string(arguments, 0), (int) number(arguments, 1));
        mqtt.setUserName(string(arguments, 2));
        mqtt.setPassword(string(arguments, 3));
        state.connection = mqtt.blockingConnection();
        state.connection.connect();
        state.lastError = "";
        return Value.bool(true);
      } catch (Exception exception) {
        state.lastError = message(exception);
        return Value.bool(false);
      }
    }
    if ("disconnect".equals(method)) {
      try {
        disconnect(state);
        state.lastError = "";
        return Value.bool(true);
      } catch (Exception exception) {
        state.lastError = message(exception);
        return Value.bool(false);
      }
    }
    if ("last_error".equals(method)) {
      return Value.string(state.lastError);
    }
    if ("publish".equals(method)) {
      try {
        if (state.connection == null) {
          return Value.bool(false);
        }
        state.connection.publish(string(arguments, 0), string(arguments, 1).getBytes(StandardCharsets.UTF_8), QoS.AT_LEAST_ONCE, false);
        state.lastError = "";
        return Value.bool(true);
      } catch (Exception exception) {
        state.lastError = message(exception);
        return Value.bool(false);
      }
    }
    if ("subscribe".equals(method)) {
      try {
        if (state.connection == null) {
          return Value.bool(false);
        }
        state.connection.subscribe(new Topic[]{new Topic(string(arguments, 0), qos(arguments, 1))});
        state.lastError = "";
        return Value.bool(true);
      } catch (Exception exception) {
        state.lastError = message(exception);
        return Value.bool(false);
      }
    }
    if ("unsubscribe".equals(method)) {
      try {
        if (state.connection == null) {
          return Value.bool(false);
        }
        state.connection.unsubscribe(new String[]{string(arguments, 0)});
        state.lastError = "";
        return Value.bool(true);
      } catch (Exception exception) {
        state.lastError = message(exception);
        return Value.bool(false);
      }
    }
    if ("receive".equals(method)) {
      try {
        if (state.connection == null) {
          return Value.nil();
        }
        Message message = state.connection.receive(number(arguments, 0), TimeUnit.MILLISECONDS);
        if (message == null) {
          return Value.nil();
        }
        try {
          return Value.list(List.of(Value.string(message.getTopic()), Value.string(new String(message.getPayload(), StandardCharsets.UTF_8))));
        } finally {
          message.ack();
        }
      } catch (Exception exception) {
        state.lastError = message(exception);
        return Value.nil();
      }
    }
    throw new IllegalArgumentException("Unknown method '" + method + "' on " + type + ".");
  }

  private static void disconnect(MqttState state) throws Exception {
    if (state.connection != null) {
      try {
        state.connection.disconnect();
      } finally {
        state.connection = null;
      }
    }
  }

  private static String message(Exception exception) {
    String message = exception.getMessage();
    return message == null || message.isEmpty() ? exception.getClass().getSimpleName() : message;
  }

  @Override
  public void release(ObjectHandle handle, String type) {
    MqttState state = states.remove(handle.value());
    if (state != null && state.connection != null) {
      try { disconnect(state); } catch (Exception ignored) { }
    }
  }

  private static final class MqttState {
    BlockingConnection connection;
    String lastError = "";
  }
}
