package kr.ac.mjc.codemarket.support;

import java.util.ArrayList;
import java.util.List;
import kr.ac.mjc.codemarket.common.mail.MailGateway;
import kr.ac.mjc.codemarket.common.mail.MailMessage;

public class FakeMailGateway implements MailGateway {

    private final List<MailMessage> sent = new ArrayList<>();

    @Override
    public void send(MailMessage message) {
        sent.add(message);
    }

    public int sentCount() {
        return sent.size();
    }

    public MailMessage lastTo(String email) {
        for (int i = sent.size() - 1; i >= 0; i--) {
            if (sent.get(i).to().equals(email)) {
                return sent.get(i);
            }
        }
        throw new AssertionError("no mail to " + email);
    }

    public void clear() {
        sent.clear();
    }
}
