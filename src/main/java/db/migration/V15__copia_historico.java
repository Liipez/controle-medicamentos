package db.migration;

import br.com.controlemedicamentos.historico.CopiaHistorico;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.Statement;

/** Copia para o histórico o que o banco já tinha antes da V14 (doses, compras, remédios, receitas). */
public class V15__copia_historico extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement st = context.getConnection().createStatement()) {
            st.execute(CopiaHistorico.SQL);
        }
    }
}
