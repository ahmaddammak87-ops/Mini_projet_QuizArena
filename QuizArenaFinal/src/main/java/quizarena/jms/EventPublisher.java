package quizarena.jms;

import org.apache.activemq.ActiveMQConnectionFactory;

import javax.jms.*;
import java.util.function.Consumer;

/** Publie les evenements de la partie sur le Topic (non persistant). */
public class EventPublisher implements Consumer<String>, AutoCloseable {
    public static final String TOPIC = "quizarena.evenements";

    private final Connection connection;
    private final Session session;
    private final MessageProducer producer;

    public EventPublisher(String brokerUrl) throws JMSException {
        connection = new ActiveMQConnectionFactory(brokerUrl).createConnection();
        connection.start();
        session = connection.createSession(false, Session.AUTO_ACKNOWLEDGE);
        producer = session.createProducer(session.createTopic(TOPIC));
        producer.setDeliveryMode(DeliveryMode.NON_PERSISTENT);
    }

    @Override
    public synchronized void accept(String evenement) {
        try {
            producer.send(session.createTextMessage(evenement));
        } catch (JMSException e) {
            System.err.println("[JMS] envoi impossible : " + e.getMessage());
        }
    }

    @Override
    public void close() throws JMSException {
        session.close();
        connection.close();
    }
}
