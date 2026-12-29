package com.school.service;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Tells the office, next to the passwords of new logins, who is getting an email and who is not. */
@Component
public class LoginMailNotes {

    private final UserService users;
    private final OtpService mail;

    public LoginMailNotes(UserService users, OtpService mail) {
        this.users = users;
        this.mail = mail;
    }

    @Transactional(readOnly = true)
    public List<String> of(Collection<String> usernames) {
        if (!mail.canSendEmail()) {
            return List.of("No email was sent: sending is not set up yet. Set it up under Email, then use the envelope button under Users & roles.");
        }
        List<String> notes = new ArrayList<>();
        for (String username : usernames) {
            String address = users.contactEmail(username);
            notes.add(address == null ? username + ": no email address on record, so hand over the password yourself."
                    : username + ": a link to choose a password is being emailed to " + address + ".");
        }
        return notes;
    }
}
