package quizarena.jms;

import org.apache.activemq.ActiveMQConnectionFactory;

import javax.jms.*;
import java.util.function.Consumer;

/** Abonne asynchrone au Topic : chaque joueur recoit tous les evenements (MessageListener). */
public class EventSubscriber implements AutoCloseable {
    private final Connection connection;

    public EventSubscriber(String brokerUrl, Consumer<String> onEvent) throws JMSException {
        connection = new ActiveMQConnectionFactory(brokerUrl).createConnection();
        Session session = connection.createSession(false, Session.AUTO_ACKNOWLEDGE);
        MessageConsumer consumer = session.createConsumer(session.createTopic(EventPublisher.TOPIC));
        consumer.setMessageListener(message -> {
            try {
                if (message instanceof TextMessage) {
                    onEvent.accept(((TextMessage) message).getText());
                }
            } catch (JMSException e) {
                System.err.println("[JMS] lecture impossible : " + e.getMessage());
            }
        });
        connection.start();
    }

    @Override
    public void close() throws JMSException {
        connection.close();
    }
}
