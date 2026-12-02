
package com.applyproof.unit.mailService;

import com.applyproof.mailservice.dto.request.MailRequest;
import com.applyproof.mailservice.service.MailServiceImpl;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MailServiceImplTest {

    @Mock
    private JavaMailSender javaMailSender;

    @InjectMocks
    private MailServiceImpl mailService;

    private final String from = "noreply@applyproof.com";
    private final String to = "user@example.com";
    private final String subject = "Your OTP Verification Code";
    private final String body = "Your OTP is 123456";

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(mailService, "from", from);
    }

    private MailRequest createMailRequest() {
        return new MailRequest(to, subject, body);
    }

    // --------------------------------------------------
    // sendSimpleMail()
    // --------------------------------------------------

    @Test
    void sendSimpleMail_shouldSendMailWithCorrectDetails() {

        MailRequest request = createMailRequest();

        mailService.sendSimpleMail(request);

        ArgumentCaptor<SimpleMailMessage> captor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);

        verify(javaMailSender, times(1)).send(captor.capture());

        SimpleMailMessage sentMessage = captor.getValue();

        assertEquals(from, sentMessage.getFrom());
        assertArrayEquals(new String[]{to}, sentMessage.getTo());
        assertEquals(subject, sentMessage.getSubject());
        assertEquals(body, sentMessage.getText());
    }

    @Test
    void sendSimpleMail_shouldPropagateMailSendingException() {

        MailRequest request = createMailRequest();

        doThrow(new IllegalStateException("SMTP server unavailable"))
                .when(javaMailSender)
                .send(any(SimpleMailMessage.class));

        assertThrows(
                IllegalStateException.class,
                () -> mailService.sendSimpleMail(request)
        );

        verify(javaMailSender, times(1))
                .send(any(SimpleMailMessage.class));
    }

    // --------------------------------------------------
    // sendHtmlMail()
    // --------------------------------------------------


    @Test
    void sendHtmlMail_shouldSendHtmlMailWithCorrectDetails() throws Exception {

        MailRequest request = createMailRequest();

        // Create a real MimeMessage without connecting to an SMTP server.
        MimeMessage mimeMessage = new MimeMessage(
                Session.getInstance(new Properties())
        );

        when(javaMailSender.createMimeMessage())
                .thenReturn(mimeMessage);

        mailService.sendHtmlMail(request);

        // Verify JavaMailSender interactions.
        verify(javaMailSender, times(1)).createMimeMessage();
        verify(javaMailSender, times(1)).send(mimeMessage);

        // Verify actual email properties.
        assertEquals(from, mimeMessage.getFrom()[0].toString());
        assertEquals(to, mimeMessage.getAllRecipients()[0].toString());
        assertEquals(subject, mimeMessage.getSubject());

        // Verify HTML content.
        assertTrue(mimeMessage.getContent().toString().contains(body));

        // Verify that the message is marked as HTML.
        assertTrue(mimeMessage.getDataHandler()
                .getContentType()
                .contains("text/html"));
    }


    @Test
    void sendHtmlMail_shouldWrapMailSendingException() {

        MailRequest request = createMailRequest();

        MimeMessage mimeMessage = mock(MimeMessage.class);

        when(javaMailSender.createMimeMessage())
                .thenReturn(mimeMessage);

        doThrow(new RuntimeException("SMTP server unavailable"))
                .when(javaMailSender)
                .send(mimeMessage);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> mailService.sendHtmlMail(request)
        );

        assertEquals("Could not send mail", exception.getMessage());
        assertNotNull(exception.getCause());
        assertEquals("SMTP server unavailable", exception.getCause().getMessage());

        verify(javaMailSender, times(1)).send(mimeMessage);
    }

    @Test
    void sendHtmlMail_shouldWrapMimeMessageCreationException() {

        MailRequest request = createMailRequest();

        when(javaMailSender.createMimeMessage())
                .thenThrow(new RuntimeException("Message creation failed"));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> mailService.sendHtmlMail(request)
        );

        assertEquals("Could not send mail", exception.getMessage());
        assertEquals("Message creation failed", exception.getCause().getMessage());

        verify(javaMailSender, never()).send(any(MimeMessage.class));
    }
}

