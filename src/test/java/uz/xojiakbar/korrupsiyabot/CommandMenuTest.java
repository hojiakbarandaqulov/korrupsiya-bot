package uz.xojiakbar.korrupsiyabot;

import org.junit.jupiter.api.Test;
import uz.xojiakbar.korrupsiyabot.telegram.CommandMenuService;
import static org.assertj.core.api.Assertions.*;

class CommandMenuTest {
    @Test void ownerAloneGetsTheAdminRosterAndManagementCommands() {
        assertThat(CommandMenuService.commandsFor("OWNER")).extracting(command -> command.get("command"))
                .contains("admins", "addadmin", "removeadmin", "transferowner", "requests")
                .doesNotContain("reply");
    }
    @Test void secondaryAdminSeesOnlyItsOwnWorkCommands() {
        assertThat(CommandMenuService.commandsFor("ADMIN")).extracting(command -> command.get("command"))
                .containsExactly("start");
    }
    @Test void ordinaryUsersHaveOnlyPublicCommands() {
        assertThat(CommandMenuService.commandsFor("USER")).extracting(command -> command.get("command"))
                .containsExactly("start", "myid", "help");
    }
}
