package gregtech.api.structure.error;
import gregtech.api.enums.StructureErrorId;
public class TranslatableStructureError implements StructureError{private final LangText message;public TranslatableStructureError(String key){message=new LangText(key);}public StructureErrorId getId(){return StructureErrorId.TRANSLATABLE_ERROR;}public String getDisplayString(){throw new AssertionError("never capture arbitrary display strings or args");}}
