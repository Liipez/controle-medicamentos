import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { ComprasPaciente, ItemCompra } from '../core/api';
import { AvisosService } from '../core/avisos.service';
import { lerProblema } from '../core/problema';
import { CompreiDialogComponent } from '../medicamento/comprei-dialog.component';
import { MedicamentoService } from '../medicamento/medicamento.service';
import { quantidadeTexto } from '../medicamento/unidades';
import { ComprasService } from './compras.service';
import { quandoAcaba, textoWhatsApp } from './whatsapp-compras';

/** Etapa 3: o que acaba nesta semana, de todos os pacientes, pronto para mandar no WhatsApp. */
@Component({
  selector: 'app-compras',
  imports: [MatButtonModule, MatCardModule, MatIconModule],
  templateUrl: './compras.component.html',
  styleUrl: './compras.component.scss',
})
export class ComprasComponent implements OnInit {
  private readonly servico = inject(ComprasService);
  private readonly medicamentos = inject(MedicamentoService);
  private readonly avisos = inject(AvisosService);
  private readonly dialogo = inject(MatDialog);

  readonly lista = signal<ComprasPaciente[] | null>(null);
  readonly linkWhatsApp = computed(() => {
    const l = this.lista();
    return l && l.length > 0 ? 'https://wa.me/?text=' + encodeURIComponent(textoWhatsApp(l)) : null;
  });

  readonly quantidadeTexto = quantidadeTexto;
  readonly quandoAcaba = quandoAcaba;

  ngOnInit(): void {
    this.carregar();
  }

  comprei(item: ItemCompra): void {
    this.dialogo
      .open<CompreiDialogComponent, unknown, number>(CompreiDialogComponent, {
        data: { nome: item.nome, unidade: item.unidade },
        width: '400px',
        maxWidth: '92vw',
      })
      .afterClosed()
      .subscribe((quantidade) => {
        if (!quantidade) {
          return; // cancelou
        }
        this.medicamentos.comprei(item.medicamentoId, quantidade).subscribe({
          next: () => {
            this.avisos.sucesso('Estoque atualizado');
            this.carregar();
          },
          error: (e) => this.avisos.erro(lerProblema(e).mensagem),
        });
      });
  }

  private carregar(): void {
    this.servico.listar().subscribe({
      next: (l) => this.lista.set(l),
      error: (erro) => this.avisos.erro(lerProblema(erro).mensagem),
    });
  }
}
