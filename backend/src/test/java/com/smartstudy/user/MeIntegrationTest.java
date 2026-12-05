package com.smartstudy.user;

import static org.assertj.core.api.Assertions.assertThat;

import com.smartstudy.support.ApiClient;
import com.smartstudy.support.IntegrationTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Profile, preferences, onboarding and password change through the API. */
class MeIntegrationTest extends IntegrationTestBase {

    @Autowired
    MockMvc mvc;

    ApiClient client;

    @BeforeEach
    void setUp() throws Exception {
        client = new ApiClient(mvc);
        client.registerNewStudent("Asha");
    }

    @Test
    void onboardingCanBeSkippedEntirelyAndDashboardStillWorks() throws Exception {
        MvcResult r = client.postJson("/api/me/onboarding", "{}");
        assertThat(r.getResponse().getStatus()).isEqualTo(200);
        assertThat(r.getResponse().getContentAsString()).contains("\"onboardingCompleted\":true");
        MvcResult dash = client.get("/api/dashboard");
        assertThat(dash.getResponse().getStatus()).isEqualTo(200);
        assertThat(dash.getResponse().getContentAsString()).contains("nextUp").contains("\"MUST\":[]");
    }

    @Test
    void onboardingAnswersAreSaved() throws Exception {
        client.postJson("/api/me/onboarding", """
                {"primaryIntent":"SKILLS","dailyStudyMinutes":60,"explanationStyle":"SIMPLE","prefersVisuals":false,
                 "interests":["Python"," Python ","Finance"],"assistantName":"Mira"}""");
        String prefs = client.get("/api/me/preferences").getResponse().getContentAsString();
        assertThat(prefs).contains("\"dailyStudyMinutes\":60").contains("\"explanationStyle\":\"SIMPLE\"")
                .contains("\"interests\":[\"Python\",\"Finance\"]").contains("\"prefersVisuals\":false");
        assertThat(client.get("/api/companion/settings").getResponse().getContentAsString())
                .contains("\"assistantName\":\"Mira\"");
        assertThat(client.get("/api/dashboard").getResponse().getContentAsString())
                .contains("Create your first skill goal");
    }

    @Test
    void preferencesRoundTripIncludingJsonbAndArrays() throws Exception {
        MvcResult r = client.putJson("/api/me/preferences", """
                {"dailyStudyMinutes":30,"weekdayMinutes":{"MONDAY":60,"SATURDAY":120},"restDays":["SUNDAY"],
                 "explanationStyle":"DETAILED","prefersVisuals":true,"preferredLanguage":"en","interests":["AI"],
                 "reducedMotion":true,"theme":"DARK","serifLessons":true,"textScale":"LG","sectionBalance":70,
                 "skillsPaused":false,"remindersEnabled":false,"quietHours":{"start":"22:00","end":"07:00"}}""");
        assertThat(r.getResponse().getStatus()).isEqualTo(200);
        String body = client.get("/api/me/preferences").getResponse().getContentAsString();
        assertThat(body).contains("\"MONDAY\":60").contains("\"restDays\":[\"SUNDAY\"]").contains("\"theme\":\"DARK\"")
                .contains("\"start\":\"22:00\"").contains("\"sectionBalance\":70");
    }

    @Test
    void moreThanTwoRestDaysIsRejected() throws Exception {
        MvcResult r = client.putJson("/api/me/preferences", """
                {"dailyStudyMinutes":30,"restDays":["SUNDAY","SATURDAY","FRIDAY"],"explanationStyle":"BALANCED",
                 "prefersVisuals":true,"preferredLanguage":"en","interests":[],"theme":"SYSTEM","textScale":"MD",
                 "sectionBalance":60}""");
        assertThat(r.getResponse().getStatus()).isEqualTo(400);
        assertThat(r.getResponse().getContentAsString()).contains("restDays");
    }

    @Test
    void invalidTimezoneIsRejected() throws Exception {
        MvcResult r = client.putJson("/api/me/profile", "{\"displayName\":\"Asha\",\"timezone\":\"Mars/Base\"}");
        assertThat(r.getResponse().getStatus()).isEqualTo(400);
        assertThat(r.getResponse().getContentAsString()).contains("timezone");
    }

    @Test
    void changePasswordRequiresCurrentPassword() throws Exception {
        MvcResult wrong = client.postJson("/api/me/password",
                "{\"currentPassword\":\"not it at all\",\"newPassword\":\"green tea evening\"}");
        assertThat(wrong.getResponse().getStatus()).isEqualTo(400);
        MvcResult ok = client.postJson("/api/me/password",
                "{\"currentPassword\":\"" + ApiClient.PASSWORD + "\",\"newPassword\":\"green tea evening\"}");
        assertThat(ok.getResponse().getStatus()).isEqualTo(204);
    }

    @Test
    void eachStudentOnlySeesTheirOwnPreferences() throws Exception {
        client.putJson("/api/me/preferences", """
                {"dailyStudyMinutes":90,"restDays":[],"explanationStyle":"BALANCED","prefersVisuals":true,
                 "preferredLanguage":"en","interests":["Secret-Interest-A"],"theme":"SYSTEM","textScale":"MD",
                 "sectionBalance":60}""");
        ApiClient other = new ApiClient(mvc);
        other.registerNewStudent("Other");
        assertThat(other.get("/api/me/preferences").getResponse().getContentAsString())
                .doesNotContain("Secret-Interest-A").contains("\"dailyStudyMinutes\":30");
    }
}
