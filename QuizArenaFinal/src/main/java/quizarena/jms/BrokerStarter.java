package quizarena.jms;

import org.apache.activemq.broker.BrokerService;

/** Broker ActiveMQ embarque (cf. TP7). */
public class BrokerStarter {
    public static final String URL = "tcp://0.0.0.0:61616";
    private BrokerService broker;

    public void demarrer() throws Exception {
        broker = new BrokerService();
        broker.setBrokerName("quizarena-broker");
        broker.setPersistent(false);
        broker.setUseJmx(false);
        broker.addConnector(URL);
        broker.start();
        System.out.println("[JMS] Broker ActiveMQ demarre sur " + URL);
    }

    public void arreter() throws Exception {
        if (broker != null) {
            broker.stop();
        }
    }
}
