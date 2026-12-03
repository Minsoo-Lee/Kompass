package kompasstest;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.kompass.global.entity.SoftDeleteEntity;

/** 공통 엔티티를 시험하려고 만든 엔티티. */
// 다른 테스트가 읽지 않도록 com.kompass 밖에 둔다
@Entity
@Table(name = "entity_samples")
public class EntitySample extends SoftDeleteEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private String name;

	protected EntitySample() {
	}

	public EntitySample(String name) {
		this.name = name;
	}

	public Long getId() {
		return id;
	}

	public void rename(String name) {
		this.name = name;
	}

}
